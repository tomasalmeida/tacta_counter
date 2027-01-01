package com.tomasalmeida.tactacounter.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.tomasalmeida.tactacounter.R
import com.tomasalmeida.tactacounter.model.ScoreState
import com.tomasalmeida.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w320dp-h533dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ResultScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private lateinit var root: View

    // One point per color in the top-left corner, leaving the center of the photo empty.
    private val sixColors = TactaColor.entries.foldIndexed(ScoreState()) { index, state, color ->
        state.add(40f + index * 10f, 40f, color)
    }

    @Test
    fun controlsScoresAndColorChoicesAreReachableOnASmallPortraitPhone() {
        assertEverythingReachable()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w568dp-h320dp-land-xhdpi")
    fun controlsScoresAndColorChoicesAreReachableInLandscape() {
        assertEverythingReachable()
    }

    @Test
    @Config(qualifiers = "es-rES-w320dp-h533dp-xhdpi")
    fun everythingIsReachableInSpanishOnASmallPhone() {
        assertEverythingReachable()
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h533dp-xhdpi")
    fun englishShowsEnglishRanksAndColors() {
        show(
            ScoreState()
                .add(40f, 40f, TactaColor.BLUE)
                .add(50f, 40f, TactaColor.BLUE)
                .add(60f, 40f, TactaColor.PINK),
        )

        compose.onNodeWithText("1st  Blue", substring = true).assertIsDisplayed()
        compose.onNodeWithText("2nd  Pink", substring = true).assertIsDisplayed()
    }

    @Test
    fun emptyTapAddsAtThePhotoCoordinatesInTheChosenColor() {
        show(ScoreState())
        compose.onNodeWithText("Nenhum ponto detectado. Tente uma foto mais nítida.").assertIsDisplayed()
        compose.onNodeWithText("Desfazer").assertIsNotEnabled()

        compose.onNodeWithTag("photo").performTouchInput { click(center) }
        compose.onNodeWithText("Adicionar ponto").assertIsDisplayed()
        compose.onNodeWithText("Azul").performClick()

        compose.onNodeWithText("Adicionar ponto").assertDoesNotExist()
        assertEquals(listOf("add 200 150 BLUE"), events)
    }

    @Test
    fun markerTapOffersRecolorAndRemove() {
        show(ScoreState().add(200f, 150f, TactaColor.ORANGE))

        compose.onNodeWithTag("photo").performTouchInput { click(center) }
        compose.onNodeWithText("Corrigir ponto").assertIsDisplayed()
        compose.onNodeWithText("Rosa").performClick()
        compose.onNodeWithText("Corrigir ponto").assertDoesNotExist()

        compose.onNodeWithTag("photo").performTouchInput {
            advanceEventTime(1_000)
            click(center)
        }
        compose.onNodeWithText("Remover ponto").performClick()

        assertEquals(listOf("recolor 1 PINK", "remove 1"), events)
    }

    @Test
    fun correctionDialogSaysWhichColorTheTappedPointHas() {
        show(ScoreState().add(200f, 150f, TactaColor.GREEN))

        compose.onNodeWithTag("photo").performTouchInput { click(center) }

        compose.onNodeWithText("Cor atual: Verde", substring = true).assertIsDisplayed()
    }

    @Test
    fun tappedMarkerIsHighlightedWhileItsDialogIsOpen() {
        show(ScoreState().add(200f, 150f, TactaColor.GREEN))
        assertTrue(besideMarker() > 0.9f)

        compose.onNodeWithTag("photo").performTouchInput { click(center) }
        assertTrue(besideMarker() < 0.1f)

        compose.onNodeWithText("Fechar").performClick()
        assertTrue(besideMarker() > 0.9f)
    }

    /** Luminance 14 dp right of the photo's center: outside a plain marker, on the highlight's edge. */
    private fun besideMarker(): Float {
        val center = compose.onNodeWithTag("photo").fetchSemanticsNode().boundsInRoot.center
        // Drawn by hand because captureToImage never completes under Robolectric.
        return compose.runOnIdle {
            val screen = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(screen))
            Color.luminance(screen.getPixel(center.x.toInt() + 28, center.y.toInt()))
        }
    }

    private fun assertEverythingReachable() {
        show(sixColors)
        val context = RuntimeEnvironment.getApplication()
        val toolbar = listOf(R.string.undo, R.string.hide_markers, R.string.new_photo, R.string.zoom_fit)
        (toolbar.map(context::getString) + listOf("+", "−")).forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        val colorNames = TactaColor.entries.map { context.getString(it.nameRes) }
        colorNames.forEach { name ->
            compose.onNodeWithTag("scores").performScrollToNode(hasText(name, substring = true))
            compose.onNodeWithText(name, substring = true).assertIsDisplayed()
        }
        compose.onNodeWithTag("photo").performTouchInput { click(center) }
        colorNames.forEach { name ->
            // Score rows contain the name too, but only the picker has it as the whole text.
            compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText(context.getString(R.string.cancel)).assertIsDisplayed()
    }

    private fun show(state: ScoreState) {
        val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        compose.setContent {
            root = LocalView.current
            ResultScreen(
                bitmap = bitmap,
                state = state,
                loading = false,
                onAdd = { x, y, color -> events += "add ${x.roundToInt()} ${y.roundToInt()} $color" },
                onRecolor = { id, color -> events += "recolor $id $color" },
                onRemove = { events += "remove $it" },
                onUndo = { events += "undo" },
                onToggleMarkers = { events += "markers" },
                onNewPhoto = { events += "new" },
            )
        }
    }
}
