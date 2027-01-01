package com.robsonbaioco.tactacounter.cv

import org.junit.Assert.assertTrue
import org.junit.Test

class PointClassifierTest {
    @Test fun blankImageHasNoPoints() {
        val pixels = ByteArray(40 * 40 * 4) { index -> if (index % 4 == 3) 0xFF.toByte() else 0xFF.toByte() }
        assertTrue(detectPoints(RgbaImage(40, 40, pixels)).points.isEmpty())
    }

    @Test fun coloredBoardsProducePlausiblePointCounts() {
        val image = loadFixture("game-2026-09-01-153937.jpeg")
        val result = detectPoints(image)
        assertTrue("detector returned no usable marks", result.points.isNotEmpty())
        assertTrue(result.colors.isNotEmpty())
    }
}
