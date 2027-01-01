package com.robsonbaioco.tactacounter.cv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ImageOpsTest {
    @Test
    fun limitSizeNeverUpscalesAndCapsLongestSideAt2400() {
        val image = solidImage(4800, 2400, red = 80, green = 100, blue = 120)

        val scaled = limitSize(image)

        assertEquals(2400, scaled.width)
        assertEquals(1200, scaled.height)
        assertEquals(80, scaled.channel(0, 0, 0))
        assertEquals(100, scaled.channel(0, 0, 1))
        assertEquals(120, scaled.channel(0, 0, 2))
        assertSame(scaled, limitSize(scaled))
    }

    @Test
    fun whiteBalanceLeavesImageUnchangedWhenReferenceWhiteIsInsufficient() {
        val image = solidImage(7, 7, red = 180, green = 140, blue = 100)

        assertSame(image, whiteBalance(image))
    }

    @Test
    fun boxMeanMatchesNaiveWindowAtEdges() {
        val source = byteArrayOf(0, 10, 20, 30, 40, 50)

        val means = boxMean(source, width = 3, height = 2, radius = 1)

        val expected = floatArrayOf(20f, 25f, 30f, 20f, 25f, 30f)
        expected.indices.forEach { index -> assertEquals(expected[index], means[index], 0.001f) }
    }
}

private fun RgbaImage.channel(x: Int, y: Int, channel: Int): Int =
    pixels[(y * width + x) * 4 + channel].toInt() and 0xFF

private fun solidImage(width: Int, height: Int, red: Int, green: Int, blue: Int): RgbaImage {
    val pixels = ByteArray(width * height * 4)
    for (offset in pixels.indices step 4) {
        pixels[offset] = red.toByte()
        pixels[offset + 1] = green.toByte()
        pixels[offset + 2] = blue.toByte()
        pixels[offset + 3] = 0xFF.toByte()
    }
    return RgbaImage(width, height, pixels)
}
