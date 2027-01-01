package com.tomasalmeida.tactacounter.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.tomasalmeida.tactacounter.R
import com.tomasalmeida.tactacounter.cv.DetectionResult
import com.tomasalmeida.tactacounter.cv.RgbaImage
import com.tomasalmeida.tactacounter.cv.areaDownscale
import com.tomasalmeida.tactacounter.cv.detectPoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class LoadedPhoto(val bitmap: Bitmap, val detection: DetectionResult)

/** A load failure the player can be told about, in the phone's language. */
class PhotoLoadException(@StringRes val messageRes: Int) : IllegalArgumentException()

/** Decodes a content URI into a bounded, oriented bitmap and detects its points in memory. */
suspend fun loadAndDetect(context: Context, uri: Uri): LoadedPhoto {
    val bitmap = withContext(Dispatchers.IO) { decodeWorkingBitmap(context, uri) }
    val detection = withContext(Dispatchers.Default) {
        detectPoints(bitmapToRgba(bitmap))
    }
    return LoadedPhoto(bitmap, detection)
}

private fun decodeWorkingBitmap(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = resolver.openInputStream(uri)
        ?: throw PhotoLoadException(R.string.error_open_photo)
    boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw PhotoLoadException(R.string.error_invalid_image)

    val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
    val sampleSize = sampleSizeForLongestSide(largestSide)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw PhotoLoadException(R.string.error_invalid_image)
    val orientation = resolver.openInputStream(uri)?.use { input ->
        ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL

    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest > MAX_WORKING_SIDE) {
        // The detector's own area average: Bitmap's bilinear scaling turns a card number into a point.
        val source = bitmap
        val scaled = areaDownscale(source.width, source.height, MAX_WORKING_SIDE) { buffer, top, count ->
            source.getPixels(buffer, 0, source.width, 0, top, source.width, count)
        }
        bitmap = Bitmap.createBitmap(scaled.pixels, scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        source.recycle()
    }

    // Rotating after scaling means no second full-size bitmap is ever allocated.
    val transform = orientationTransform(orientation)
    if (!transform.isIdentity) {
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
        if (oriented !== bitmap) bitmap.recycle()
        bitmap = oriented
    }
    return bitmap
}

private fun orientationTransform(orientation: Int): Matrix = Matrix().apply {
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
    }
}

private fun bitmapToRgba(bitmap: Bitmap): RgbaImage {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val rgba = ByteArray(pixels.size * 4)
    pixels.forEachIndexed { index, pixel ->
        val offset = index * 4
        rgba[offset] = (pixel shr 16).toByte()
        rgba[offset + 1] = (pixel shr 8).toByte()
        rgba[offset + 2] = pixel.toByte()
        rgba[offset + 3] = (pixel ushr 24).toByte()
    }
    return RgbaImage(bitmap.width, bitmap.height, rgba)
}

/** Creates a one-shot cache file URI for the Android camera activity. */
fun createCaptureUri(context: Context): Uri {
    val directory = File(context.cacheDir, CAPTURE_DIRECTORY).apply { mkdirs() }
    val file = File(directory, "capture-${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** Removes the temporary image written by the camera when its result is discarded. */
fun deleteCapture(context: Context, uri: Uri?) {
    if (uri?.authority == "${context.packageName}.fileprovider") {
        context.contentResolver.delete(uri, null, null)
    }
}

/** Removes every camera file, including ones orphaned when the process was killed. */
fun deleteAllCaptures(context: Context) {
    File(context.cacheDir, CAPTURE_DIRECTORY).deleteRecursively()
}

private const val MAX_WORKING_SIDE = 2400
private const val CAPTURE_DIRECTORY = "captures"

internal fun sampleSizeForLongestSide(largestSide: Int): Int {
    require(largestSide > 0)
    var sampleSize = 1
    while (largestSide / (sampleSize * 2) >= MAX_WORKING_SIDE) sampleSize *= 2
    return sampleSize
}
