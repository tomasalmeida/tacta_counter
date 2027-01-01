package com.tomasalmeida.tactacounter.ui

import androidx.compose.ui.geometry.Offset

private const val MAX_ZOOM = 8f

/**
 * Where a photo is drawn inside a view. At zoom 1 the whole photo is fitted and centered;
 * pan moves a zoomed photo in view pixels. Image coordinates are working-image pixels.
 */
data class PhotoViewport(
    val imageWidth: Float,
    val imageHeight: Float,
    val viewWidth: Float,
    val viewHeight: Float,
    val zoom: Float = 1f,
    val pan: Offset = Offset.Zero,
) {
    /** View pixels per image pixel. */
    val scale: Float get() = minOf(viewWidth / imageWidth, viewHeight / imageHeight) * zoom

    /** View position of the photo's top-left corner. */
    val origin: Offset
        get() = Offset(
            (viewWidth - imageWidth * scale) / 2 + pan.x,
            (viewHeight - imageHeight * scale) / 2 + pan.y,
        )

    fun imageToScreen(x: Float, y: Float): Offset = origin + Offset(x, y) * scale

    /** Returns null for positions outside the photo. */
    fun screenToImage(x: Float, y: Float): Offset? {
        if (!(scale > 0f)) return null
        val image = (Offset(x, y) - origin) / scale
        return image.takeIf { it.x in 0f..imageWidth && it.y in 0f..imageHeight }
    }

    /** Applies a pinch or drag step, keeping the image point under the fingers there. */
    fun transform(centroid: Offset, panChange: Offset, zoomChange: Float): PhotoViewport {
        if (!(scale > 0f)) return this
        val held = (centroid - panChange - origin) / scale
        val zoomed = copy(zoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM), pan = Offset.Zero)
        return zoomed.copy(pan = centroid - held * zoomed.scale - zoomed.origin).clamped()
    }

    /** Limits pan so the photo covers the view, or stays centered on an axis where it is smaller. */
    fun clamped(): PhotoViewport {
        val maxX = maxOf(0f, (imageWidth * scale - viewWidth) / 2)
        val maxY = maxOf(0f, (imageHeight * scale - viewHeight) / 2)
        return copy(pan = Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY)))
    }
}
