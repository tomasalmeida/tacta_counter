package com.tomasalmeida.tactacounter.data

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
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
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class PhotoLoaderTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun photoDecodeAppliesExifOrientation() {
        runBlocking {
            val file = File(context.cacheDir, "rotated-test.jpg")
            PhotoLoaderTest::class.java.getResourceAsStream("/fixtures/game-2027-01-01-152311.jpeg")!!.use { input ->
                file.outputStream().use(input::copyTo)
            }
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val uri = Uri.parse("content://photo-test/rotated")
            shadowOf(context.contentResolver).registerInputStream(uri, file.inputStream())

            val loaded = loadAndDetect(context, uri)

            assertEquals(2400, loaded.bitmap.width)
            assertTrue(loaded.bitmap.height in 1350..1351)
            assertEquals(loaded.bitmap.width, loaded.detection.width)
            assertEquals(loaded.bitmap.height, loaded.detection.height)
        }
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
