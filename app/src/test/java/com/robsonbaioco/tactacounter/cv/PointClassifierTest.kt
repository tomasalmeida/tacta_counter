package com.robsonbaioco.tactacounter.cv

import com.robsonbaioco.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointClassifierTest {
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

    @Test fun realPhotoCountsStayWithinSourceTolerance() {
        val expected = mapOf(
            "game-2026-09-01-153937.jpeg" to mapOf(TactaColor.PURPLE to 51, TactaColor.GREEN to 51, TactaColor.ORANGE to 49, TactaColor.BLUE to 49, TactaColor.YELLOW to 41),
            "game-2026-09-01-154041.jpeg" to mapOf(TactaColor.PINK to 54, TactaColor.BLUE to 54, TactaColor.GREEN to 52, TactaColor.PURPLE to 51, TactaColor.ORANGE to 44, TactaColor.YELLOW to 40),
        )
        expected.forEach { (file, scores) ->
            val result = detectPoints(loadFixture(file))
            val actual = result.points.groupingBy { it.color }.eachCount()
            assertEquals("$file color set", scores.keys, actual.keys)
            scores.forEach { (color, count) -> assertTrue("$file $color: got ${actual[color]}, expected $count", kotlin.math.abs((actual[color] ?: 0) - count) <= 3) }
        }
    }

    @Test fun glassFixtureHasFiveExpectedColorsAndPlausibleScores() {
        val result = detectPoints(loadFixture("game-2026-08-24-glass.jpeg"))
        assertEquals(setOf(TactaColor.BLUE, TactaColor.ORANGE, TactaColor.PINK, TactaColor.PURPLE, TactaColor.GREEN), result.colors.toSet())
        result.colors.forEach { color ->
            val score = result.points.count { it.color == color }
            assertTrue("$color score $score outside 26..69", score in 26..69)
        }
    }

    @Test fun paletteSeparatesPurpleAndPinkFixture() {
        val result = detectPoints(loadFixture("game-2026-09-01-154041.jpeg"))
        assertTrue(result.colors.contains(TactaColor.PURPLE))
        assertTrue(result.colors.contains(TactaColor.PINK))
    }

    @Test fun recentUserPhotosRemainValidDetectorInputs() {
        listOf("game-2027-01-01-152311.jpeg", "game-2027-01-01-152312.jpeg").forEach { file ->
            val result = detectPoints(loadFixture(file))
            assertTrue("$file has invalid dimensions", result.width > 0 && result.height > 0)
            assertTrue("$file produced no detected points", result.points.isNotEmpty())
            assertTrue("$file has invalid palette order", result.colors == TactaColor.entries.filter { color -> result.points.any { it.color == color } })
            assertTrue("$file has out-of-bounds points", result.points.all { it.x in 0f..result.width.toFloat() && it.y in 0f..result.height.toFloat() })
        }
    }
}
