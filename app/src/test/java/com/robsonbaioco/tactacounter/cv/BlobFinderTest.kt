package com.robsonbaioco.tactacounter.cv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BlobFinderTest {
    @Test
    fun findBrightBlobsFindsCompactBrightDisk() {
        val image = boardImage().paintDisk(centerX = 10, centerY = 10, radius = 3)

        val blobs = findBrightBlobs(
            computePlanes(image),
            BlobParams(win = 4, delta = 25f, minWhite = 100f, maxArea = 100),
        )

        assertEquals(1, blobs.size)
        assertTrue(abs(blobs.single().x - 10.5f) < 0.5f)
        assertTrue(abs(blobs.single().y - 10.5f) < 0.5f)
        assertTrue(blobs.single().fill > 0.5f)
    }

    @Test
    fun findBrightBlobsRejectsElongatedBrightStrokeByShapeMetrics() {
        val image = boardImage().paintStroke(y = 10, left = 5, right = 15)

        val blobs = findBrightBlobs(
            computePlanes(image),
            BlobParams(win = 4, delta = 25f, minWhite = 100f, maxArea = 100),
        )

        assertEquals(1, blobs.size)
        assertTrue(blobs.single().elongation > 1.8f)
    }
}

private fun boardImage(): RgbaImage {
    val pixels = ByteArray(21 * 21 * 4)
    for (offset in pixels.indices step 4) {
        pixels[offset] = 50
        pixels[offset + 1] = 50
        pixels[offset + 2] = 50
        pixels[offset + 3] = 0xFF.toByte()
    }
    return RgbaImage(21, 21, pixels)
}

private fun RgbaImage.paintDisk(centerX: Int, centerY: Int, radius: Int): RgbaImage {
    val copy = pixels.copyOf()
    for (y in 0 until height) for (x in 0 until width) {
        val dx = x - centerX
        val dy = y - centerY
        if (dx * dx + dy * dy <= radius * radius) copy.paintWhite(x, y)
    }
    return RgbaImage(width, height, copy)
}

private fun RgbaImage.paintStroke(y: Int, left: Int, right: Int): RgbaImage {
    val copy = pixels.copyOf()
    for (x in left..right) copy.paintWhite(x, y)
    return RgbaImage(width, height, copy)
}

private fun ByteArray.paintWhite(x: Int, y: Int) {
    val offset = (y * 21 + x) * 4
    this[offset] = 240.toByte()
    this[offset + 1] = 240.toByte()
    this[offset + 2] = 240.toByte()
}
