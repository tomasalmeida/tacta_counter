package com.tomasalmeida.tactacounter.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.tomasalmeida.tactacounter.model.PointMark
import com.tomasalmeida.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Density is 2 and the canvas is 400 px wide, so a 1600x900 photo is fitted at scale 0.25.
 * Each zoom step multiplies that by 1.5. Positions are relative to the canvas center.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoCanvasTest {
    @get:Rule
    val compose = createComposeRule()

    private var points by mutableStateOf(listOf(PointMark(1, 800f, 450f, TactaColor.ORANGE)))
    private val added = mutableListOf<Offset>()
    private val tapped = mutableListOf<Long>()
    private var onImageTap by mutableStateOf<(Offset) -> Unit>({ added += it })

    @Before
    fun showPhoto() {
        val bitmap = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        compose.setContent {
            PhotoCanvas(bitmap, points, true, onImageTap, { tapped += it }, Modifier.size(200.dp, 250.dp))
        }
    }

    @Test
    fun tapsAtFitEditAMarkerAddOnThePhotoAndIgnoreTheLetterbox() {
        touch { click(center) }
        touch { click(center + Offset(100f, 40f)) }
        touch { click(Offset(centerX, 5f)) }
        touch { click(Offset(centerX, height - 5f)) }

        assertEquals(listOf(1L), tapped)
        assertAdded(Offset(1200f, 610f))
    }

    @Test
    fun markerHitRadiusIsTheSameNumberOfScreenDpAtAnyZoom() {
        touch { click(center + Offset(40f, 0f)) } // 20 dp from the marker
        touch { click(center + Offset(60f, 0f)) } // 30 dp
        assertEquals(listOf(1L), tapped)
        assertAdded(Offset(1040f, 450f))

        compose.onNodeWithText("+").performClick()
        added.clear()
        touch { click(center + Offset(40f, 0f)) }
        touch { click(center + Offset(60f, 0f)) }
        assertEquals(listOf(1L, 1L), tapped)
        assertAdded(Offset(960f, 450f))
    }

    @Test
    fun tapsOnAZoomedPhotoMapToImageCoordinatesAndKeepTheLetterboxInert() {
        compose.onNodeWithText("+").performClick()
        touch { click(center + Offset(75f, -30f)) }
        touch { click(Offset(centerX, 5f)) }

        assertAdded(Offset(1000f, 370f))
        assertTrue(tapped.isEmpty())
    }

    @Test
    fun draggingPansWithinBoundsWithoutTapping() {
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("+").performClick()

        touch { swipe(center + Offset(180f, 0f), center + Offset(-180f, 0f)) }
        touch { swipe(center + Offset(180f, 0f), center + Offset(-180f, 0f)) }
        assertTrue(added.isEmpty() && tapped.isEmpty())

        // The right edge of the photo stops at the right edge of the canvas.
        touch { click(Offset(width - 90f, centerY)) }
        assertAdded(Offset(1440f, 450f))

        compose.runOnIdle { points = points + PointMark(2, 1440f, 450f, TactaColor.BLUE) }
        touch { click(Offset(width - 70f, centerY)) } // 10 dp from the new marker
        assertEquals(listOf(2L), tapped)
    }

    @Test
    fun draggingTheFittedPhotoNeitherMovesNorTapsIt() {
        touch { swipe(center + Offset(-100f, 0f), center + Offset(100f, 60f)) }
        touch { swipe(center, center + Offset(60f, 0f)) }
        assertTrue(added.isEmpty() && tapped.isEmpty())

        touch { click(center + Offset(100f, 0f)) }
        assertAdded(Offset(1200f, 450f))
    }

    @Test
    fun pinchZoomsWithoutTappingAndFitRestoresTheWholePhoto() {
        touch {
            pinch(
                center + Offset(-40f, 0f), center + Offset(-140f, 0f),
                center + Offset(40f, 0f), center + Offset(140f, 0f),
            )
        }
        assertTrue(added.isEmpty() && tapped.isEmpty())

        touch { click(center + Offset(100f, 0f)) }
        assertTrue("pinch did not zoom: $added", added.single().x in 801f..1100f)

        added.clear()
        compose.onNodeWithText("Ajustar").performClick()
        touch { click(center + Offset(100f, 0f)) }
        assertAdded(Offset(1200f, 450f))
    }

    @Test
    fun zoomOutButtonStopsAtFit() {
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("−").performClick()
        compose.onNodeWithText("−").performClick()
        touch { click(center + Offset(100f, 0f)) }

        assertAdded(Offset(1200f, 450f))
    }

    @Test
    fun tapsUseTheLatestPointsAndCallbacks() {
        touch { click(center + Offset(100f, 0f)) }
        val replaced = mutableListOf<Offset>()
        compose.runOnIdle {
            points = listOf(PointMark(7, 1200f, 450f, TactaColor.BLUE))
            onImageTap = { replaced += it }
        }

        touch { click(center + Offset(100f, 0f)) }
        touch { click(center) }

        assertEquals(listOf(7L), tapped)
        assertEquals(1, added.size)
        assertEquals(1, replaced.size)
    }

    private fun touch(gesture: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag("photo").performTouchInput {
            // Keeps consecutive clicks from being merged into one gesture stream.
            advanceEventTime(1_000)
            gesture()
        }
        compose.waitForIdle()
    }

    private fun assertAdded(expected: Offset) {
        assertEquals("taps added: $added", 1, added.size)
        assertEquals(expected.x, added.single().x, 0.5f)
        assertEquals(expected.y, added.single().y, 0.5f)
    }
}
