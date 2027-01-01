package com.tomasalmeida.tactacounter.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoViewportTest {
    @Test
    fun screenToImageCoordinatesRoundTripAtFitAndZoom() {
        val fit = PhotoViewport(1600f, 900f, 400f, 400f)
        val imagePoint = Offset(725f, 380f)
        assertEquals(imagePoint.x, fit.screenToImage(fit.imageToScreen(imagePoint.x, imagePoint.y).x, fit.imageToScreen(imagePoint.x, imagePoint.y).y)!!.x, 0.001f)
        assertEquals(imagePoint.y, fit.screenToImage(fit.imageToScreen(imagePoint.x, imagePoint.y).x, fit.imageToScreen(imagePoint.x, imagePoint.y).y)!!.y, 0.001f)

        val zoomed = fit.copy(zoom = 2.4f, pan = Offset(-70f, 25f))
        val screen = zoomed.imageToScreen(imagePoint.x, imagePoint.y)
        val recovered = zoomed.screenToImage(screen.x, screen.y)
        assertNotNull(recovered)
        assertEquals(imagePoint.x, recovered!!.x, 0.001f)
        assertEquals(imagePoint.y, recovered.y, 0.001f)
    }

    // 1600x900 in a 400x400 view: scale 0.25, image spans y = 87.5..312.5.
    private val fit = PhotoViewport(1600f, 900f, 400f, 400f)

    @Test
    fun letterboxAndUnmeasuredViewHaveNoImageCoordinates() {
        assertEquals(Offset(800f, 450f), fit.screenToImage(200f, 200f))
        assertNull(fit.screenToImage(200f, 80f))
        assertNull(fit.screenToImage(200f, 320f))
        assertNull(PhotoViewport(1600f, 900f, 0f, 0f).screenToImage(0f, 0f))
    }

    @Test
    fun zoomKeepsTheImagePointUnderTheFingers() {
        val finger = Offset(300f, 220f)
        val before = fit.screenToImage(finger.x, finger.y)!!

        val zoomed = fit.transform(finger, Offset.Zero, 3f)

        assertOffsetEquals(finger, zoomed.imageToScreen(before.x, before.y))
    }

    @Test
    fun zoomIsLimitedBetweenFitAndEightTimes() {
        val center = Offset(200f, 200f)

        assertEquals(8f, fit.transform(center, Offset.Zero, 100f).zoom, 0f)
        assertEquals(fit, fit.transform(center, Offset.Zero, 3f).transform(center, Offset(90f, 0f), 0.01f))
    }

    @Test
    fun panCannotMoveTheImageAwayFromTheViewEdges() {
        val zoomed = fit.transform(Offset(200f, 200f), Offset.Zero, 3f)

        val topLeft = zoomed.transform(Offset(200f, 200f), Offset(10_000f, 10_000f), 1f)
        val bottomRight = zoomed.transform(Offset(200f, 200f), Offset(-10_000f, -10_000f), 1f)

        assertOffsetEquals(Offset(0f, 0f), topLeft.imageToScreen(0f, 0f))
        assertOffsetEquals(Offset(400f, 400f), bottomRight.imageToScreen(1600f, 900f))
    }

    @Test
    fun axisSmallerThanTheViewStaysCentered() {
        val dragged = fit.transform(Offset(200f, 200f), Offset(50f, 70f), 1.5f)

        // 600x337.5 image: x can pan, y is still smaller than the view.
        assertEquals(200f, dragged.imageToScreen(800f, 450f).y, 0.001f)
        assertEquals(fit, fit.transform(Offset(200f, 200f), Offset(50f, 70f), 1f))
    }

    private fun assertOffsetEquals(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.001f)
        assertEquals(expected.y, actual.y, 0.001f)
    }
}
