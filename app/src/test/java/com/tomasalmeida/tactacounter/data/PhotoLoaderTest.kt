package com.tomasalmeida.tactacounter.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.tomasalmeida.tactacounter.cv.expectedScores
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoLoaderTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun validImageBoundsProbeContinuesToDecodeAndAppliesExifOrientation() {
        runBlocking {
            val file = File(context.cacheDir, "rotated-test.jpg")
            PhotoLoaderTest::class.java.getResourceAsStream("/photo-rotated.jpg")!!.use { input ->
                file.outputStream().use(input::copyTo)
            }
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val uri = Uri.fromFile(file)

            val loaded = loadAndDetect(context, uri)

            assertEquals(2, loaded.bitmap.width)
            assertEquals(4, loaded.bitmap.height)
            assertEquals(loaded.bitmap.width, loaded.detection.width)
            assertEquals(loaded.bitmap.height, loaded.detection.height)
        }
    }

    @Test
    fun largePhotosAreResizedToExactlyTheWorkingSize() {
        // 4500 is one of the sizes where ceil of the float product gives 2401.
        listOf(
            Triple(4032, 3024, 2400 to 1800),
            Triple(4500, 3000, 2400 to 1600),
            Triple(3000, 4096, 1758 to 2400),
        ).forEach { (width, height, expected) ->
            val loaded = runBlocking { loadAndDetect(context, jpeg(width, height)) }

            assertEquals("${width}x$height", expected, loaded.bitmap.width to loaded.bitmap.height)
        }
    }

    @Test
    fun largeRotatedPhotosAreOrientedAndResizedTogether() {
        val uri = jpeg(4032, 3024, ExifInterface.ORIENTATION_ROTATE_90) { canvas ->
            canvas.drawRect(0f, 0f, 2016f, 3024f, Paint().apply { color = Color.rgb(230, 60, 60) })
            canvas.drawRect(2016f, 0f, 4032f, 3024f, Paint().apply { color = Color.rgb(60, 60, 230) })
        }

        val bitmap = runBlocking { loadAndDetect(context, uri) }.bitmap

        assertEquals(1800 to 2400, bitmap.width to bitmap.height)
        // A clockwise quarter turn moves the left half to the top.
        assertTrue(Color.red(bitmap.getPixel(900, 600)) > 200)
        assertTrue(Color.blue(bitmap.getPixel(900, 1800)) > 200)
    }

    @Test
    fun realPhotosKeepTheirExactScoresThroughTheLoader() {
        listOf("game-2027-01-01-152311.jpeg", "game-2027-01-01-152312.jpeg").forEach { name ->
            val file = File(context.cacheDir, name)
            PhotoLoaderTest::class.java.getResourceAsStream("/fixtures/$name")!!.use { input ->
                file.outputStream().use(input::copyTo)
            }

            val loaded = runBlocking { loadAndDetect(context, Uri.fromFile(file)) }

            assertEquals(name, 1350 to 2400, loaded.bitmap.width to loaded.bitmap.height)
            assertEquals(name, expectedScores(name), loaded.detection.points.groupingBy { it.color }.eachCount())
        }
    }

    private fun jpeg(
        width: Int,
        height: Int,
        orientation: Int? = null,
        draw: (Canvas) -> Unit = {},
    ): Uri {
        val file = File(context.cacheDir, "${width}x$height.jpg")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.GRAY)
        draw(Canvas(bitmap))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        if (orientation != null) {
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }
        }
        return Uri.fromFile(file)
    }

    @Test
    fun loadAndDetectRejectsNonImageContent() {
        val uri = Uri.parse("content://photo-test/not-an-image")
        shadowOf(context.contentResolver).registerInputStream(uri, "plain text".byteInputStream())

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { loadAndDetect(context, uri) }
        }
    }

    @Test
    fun captureUriUsesCacheProviderAndCanBeDeleted() {
        val uri = createCaptureUri(context)
        context.contentResolver.openOutputStream(uri)!!.use { it.write(byteArrayOf(1, 2, 3)) }

        assertEquals("${context.packageName}.fileprovider", uri.authority)
        assertTrue(context.contentResolver.delete(uri, null, null) > 0)
    }
}
