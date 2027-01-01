package com.tomasalmeida.tactacounter.cv

import com.tomasalmeida.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointClassifierTest {
    @Test fun regionMeterBoundsAndReusesTraversalQueue() {
        val width = 20; val height = 20
        val pixels = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            pixels[i * 4] = 200.toByte(); pixels[i * 4 + 1] = 20; pixels[i * 4 + 2] = 30; pixels[i * 4 + 3] = 0xff.toByte()
        }
        val image = RgbaImage(width, height, pixels)
        val planes = Planes(width, height, image, ByteArray(400), IntArray(400), ByteArray(400), ByteArray(400))
        val meter = RegionMeter(planes, maxQueueSize = 12)
        val ring = IntArray(400) { it }
        val measured = meter.measure(10.0, 10.0, ring, intArrayOf(200, 20, 30), 12)
        assertTrue("queue exceeds configured cap", meter.queueCapacity <= 12)
        assertEquals("seed insertion exceeded the region cap", 12.0, measured.first, 0.0)
        assertTrue("reused queue changed capacity", meter.queueCapacity <= 12)
    }

    @Test fun detectorReturnsEmptyForBlankImage() {
        val pixels = ByteArray(80 * 80 * 4) { 0xff.toByte() }
        val result = detectPoints(RgbaImage(80, 80, pixels))
        assertTrue(result.points.isEmpty())
        assertTrue(result.colors.isEmpty())
    }

    @Test fun classifierRejectsWhiteMarksOutsideUniformColoredRegion() {
        val w = 160; val h = 120
        val bytes = ByteArray(w * h * 4)
        for (y in 0 until h) for (x in 0 until w) {
            val i = (y * w + x) * 4
            val white = x in 58..66 && y in 53..61
            bytes[i] = if (white) 245.toByte() else 90.toByte()
            bytes[i + 1] = if (white) 245.toByte() else 90.toByte()
            bytes[i + 2] = if (white) 245.toByte() else 90.toByte()
            bytes[i + 3] = 0xff.toByte()
        }
        assertTrue(detectPoints(RgbaImage(w, h, bytes)).points.isEmpty())
    }

    @Test fun recentUserPhotosRemainValidDetectorInputs() {
        listOf("game-2027-01-01-152311.jpeg", "game-2027-01-01-152312.jpeg").forEach { file ->
            val result = detectPoints(loadFixture(file))
            val expected = expectedScores(file)
            val actual = result.points.groupingBy { it.color }.eachCount()
            assertTrue("$file has invalid dimensions", result.width > 0 && result.height > 0)
            assertTrue("$file produced no detected points", result.points.isNotEmpty())
            assertEquals("$file color set", expected.keys, actual.keys)
            expected.forEach { (color, score) -> assertEquals("$file $color score", score, actual[color]) }
            assertTrue("$file has invalid palette order", result.colors == TactaColor.entries.filter { color -> result.points.any { it.color == color } })
            assertTrue("$file has out-of-bounds points", result.points.all { it.x in 0f..result.width.toFloat() && it.y in 0f..result.height.toFloat() })
        }
    }

    private fun expectedScores(file: String): Map<TactaColor, Int> {
        val json = requireNotNull(javaClass.getResourceAsStream("/fixtures/expected.json"))
            .bufferedReader().use { it.readText() }
        val body = Regex("\\\"${Regex.escape(file)}\\\"\\s*:\\s*\\{([^}]*)}")
            .find(json)?.groupValues?.get(1) ?: error("Missing expected scores for $file")
        return Regex("\\\"([a-z]+)\\\"\\s*:\\s*(\\d+)")
            .findAll(body)
            .associate { TactaColor.valueOf(it.groupValues[1].uppercase()) to it.groupValues[2].toInt() }
    }
}
