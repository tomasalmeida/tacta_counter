package com.tomasalmeida.tactacounter

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.content.FileProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.OutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private val captures get() = File(app.cacheDir, "captures").listFiles().orEmpty().toList()

    // FileProvider caches its roots statically, but every Robolectric test gets a new cache directory.
    @Before
    @After
    fun resetFileProviderCache() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    @Test
    fun correctionsSurviveRecreationAndCanBeUndoneOrDiscarded() {
        val controller = launch()
        pick(controller.get(), photoFile())
        awaitText("Nova foto")

        addBluePoint()
        controller.recreate()
        compose.waitForIdle()

        compose.onNodeWithText("1º  Azul", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Ocultar marcadores").performClick()
        controller.recreate()
        compose.waitForIdle()
        compose.onNodeWithText("Mostrar marcadores").assertIsDisplayed()

        compose.onNodeWithText("Desfazer").performClick()
        compose.onNodeWithText("Azul", substring = true).assertDoesNotExist()

        compose.onNodeWithText("Nova foto").performClick()
        compose.onNodeWithText("Tirar foto").assertIsDisplayed()
    }

    @Test
    fun changingThePhoneLanguageKeepsTheCorrections() {
        val controller = launch()
        pick(controller.get(), photoFile())
        awaitText("Nova foto")
        addBluePoint()

        RuntimeEnvironment.setQualifiers("+es-rES")
        controller.recreate()
        compose.waitForIdle()

        compose.onNodeWithText("1.º  Azul", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Nueva foto").assertIsDisplayed()
    }

    @Test
    fun captureIsProcessedAfterRotationWhileTheCameraIsOpen() {
        val controller = launch()
        val (requestCode, uri) = openCamera(controller.get())
        controller.recreate()
        compose.waitForIdle()

        writePhoto(uri)
        deliver(controller.get(), requestCode, Activity.RESULT_OK)

        awaitText("Nova foto")
        assertEquals(emptyList<File>(), captures)
    }

    @Test
    fun captureIsProcessedAfterTheActivityIsRestoredFromSavedState() {
        val first = launch()
        val (requestCode, uri) = openCamera(first.get())
        writePhoto(uri)
        val savedState = Bundle()
        first.pause().saveInstanceState(savedState).stop().destroy()

        val restored = launch(savedState)
        deliver(restored.get(), requestCode, Activity.RESULT_OK)

        awaitText("Nova foto")
        assertEquals(emptyList<File>(), captures)
    }

    @Test
    fun cancelledCaptureIsDeleted() {
        val controller = launch()
        val (requestCode, uri) = openCamera(controller.get())
        writePhoto(uri)

        deliver(controller.get(), requestCode, Activity.RESULT_CANCELED)

        assertEquals(emptyList<File>(), captures)
        compose.onNodeWithText("Tirar foto").assertIsEnabled()
    }

    @Test
    fun leavingTheAppWhileTheCameraIsOpenDeletesTheCapture() {
        val controller = launch()
        val (_, uri) = openCamera(controller.get())
        writePhoto(uri)

        controller.get().finish()
        controller.pause().stop().destroy()

        assertEquals(emptyList<File>(), captures)
    }

    @Test
    fun freshStartDeletesCapturesLeftByAKilledProcess() {
        File(app.cacheDir, "captures").mkdirs()
        File(app.cacheDir, "captures/capture-orphan.jpg").writeText("orphan")

        launch()

        assertEquals(emptyList<File>(), captures)
    }

    @Test
    fun missingCameraAppShowsAnErrorAndLeavesNoFile() {
        launch()
        shadowOf(app).checkActivities(true)

        compose.onNodeWithText("Tirar foto").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Nenhum aplicativo de câmera disponível").assertIsDisplayed()
        compose.onNodeWithText("Escolher foto").assertIsEnabled()
        assertEquals(emptyList<File>(), captures)
    }

    @Test
    fun unreadableImageShowsAnErrorAndAllowsRetry() {
        val controller = launch()
        val invalid = File(app.cacheDir, "not-an-image.jpg").apply { writeText("plain text") }

        pick(controller.get(), invalid)
        awaitText("O arquivo selecionado não é uma imagem válida")
        compose.onNodeWithText("Escolher foto").assertIsEnabled()

        pick(controller.get(), photoFile())
        awaitText("Nova foto")
    }

    @Test
    fun aFailureInsideDetectionShowsATranslatedMessageThatFollowsTheLanguage() {
        val controller = launch()
        val black = File(app.cacheDir, "black.png")
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        black.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        pick(controller.get(), black)
        awaitText("Falha ao processar a foto")

        RuntimeEnvironment.setQualifiers("+es-rES")
        controller.recreate()
        compose.waitForIdle()
        compose.onNodeWithText("No se pudo procesar la foto").assertIsDisplayed()
    }

    private fun launch(savedState: Bundle? = null): ActivityController<MainActivity> {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        if (savedState == null) controller.setup() else controller.setup(savedState)
        compose.waitForIdle()
        return controller
    }

    private fun pick(activity: MainActivity, file: File) {
        compose.onNodeWithText("Escolher foto").performClick()
        compose.waitForIdle()
        val request = shadowOf(activity).nextStartedActivityForResult
        deliver(activity, request.requestCode, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
    }

    private fun openCamera(activity: MainActivity): Pair<Int, Uri> {
        compose.onNodeWithText("Tirar foto").performClick()
        compose.waitForIdle()
        val request = shadowOf(activity).nextStartedActivityForResult
        @Suppress("DEPRECATION")
        val uri = request.intent.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT)!!
        return request.requestCode to uri
    }

    private fun deliver(activity: MainActivity, requestCode: Int, resultCode: Int, data: Intent? = null) {
        compose.runOnUiThread { activity.activityResultRegistry.dispatchResult(requestCode, resultCode, data) }
        compose.waitForIdle()
    }

    private fun addBluePoint() {
        compose.onNodeWithTag("photo").performTouchInput { click(center) }
        compose.onNodeWithText("Azul").performClick()
        compose.waitForIdle()
    }

    private fun awaitText(text: String) {
        compose.waitUntil(30_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun photoFile() = File(app.cacheDir, "board.png").apply { outputStream().use(::drawBoard) }

    private fun writePhoto(uri: Uri) = app.contentResolver.openOutputStream(uri)!!.use(::drawBoard)

    private fun drawBoard(output: OutputStream) {
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.DKGRAY) }
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    }
}
