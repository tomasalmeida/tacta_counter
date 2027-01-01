package com.tomasalmeida.tactacounter.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tomasalmeida.tactacounter.R
import com.tomasalmeida.tactacounter.model.PointMark

private const val ZOOM_STEP = 1.5f
private val MARKER_RADIUS = 5.dp
private val SELECTION_RADIUS = 12.dp
private val HIT_RADIUS = 24.dp

/**
 * The photo with its point markers. Pinch or the buttons zoom, dragging pans, and a tap reports
 * either the marker under it or the image position; taps beside the photo are ignored.
 */
@Composable
fun PhotoCanvas(
    bitmap: Bitmap,
    points: List<PointMark>,
    showMarkers: Boolean,
    onImageTap: (Offset) -> Unit,
    onPointTap: (Long) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: Long? = null,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var view by remember(bitmap) {
        mutableStateOf(PhotoViewport(bitmap.width.toFloat(), bitmap.height.toFloat(), 0f, 0f))
    }
    // Read at event time so gestures never work with an outdated size, zoom or pan.
    fun viewport() = view.copy(viewWidth = size.width.toFloat(), viewHeight = size.height.toFloat()).clamped()
    fun center() = Offset(size.width / 2f, size.height / 2f)
    val currentPoints by rememberUpdatedState(points)
    val currentOnImageTap by rememberUpdatedState(onImageTap)
    val currentOnPointTap by rememberUpdatedState(onPointTap)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("photo")
                .clipToBounds()
                .background(Color.White)
                .onSizeChanged { size = it }
                .pointerInput(bitmap) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        view = viewport().transform(centroid, pan, zoom)
                    }
                }
                .pointerInput(bitmap) {
                    detectTapGestures { tap ->
                        val viewport = viewport()
                        val position = viewport.screenToImage(tap.x, tap.y) ?: return@detectTapGestures
                        fun distance(point: PointMark) =
                            (viewport.imageToScreen(point.x, point.y) - tap).getDistance()
                        val nearest = currentPoints.minByOrNull(::distance)
                        if (nearest != null && distance(nearest) <= HIT_RADIUS.toPx()) {
                            currentOnPointTap(nearest.id)
                        } else {
                            currentOnImageTap(position)
                        }
                    }
                },
        ) {
            val viewport = viewport()
            withTransform({
                translate(viewport.origin.x, viewport.origin.y)
                scale(viewport.scale, viewport.scale, Offset.Zero)
            }) { drawImage(image) }
            if (showMarkers) {
                points.forEach { point ->
                    val position = viewport.imageToScreen(point.x, point.y)
                    // The dark edge keeps a marker visible on a card of its own color.
                    drawCircle(Color.Black, MARKER_RADIUS.toPx(), position, style = Stroke(4.dp.toPx()))
                    drawCircle(Color(point.color.rgb), MARKER_RADIUS.toPx(), position, style = Stroke(2.dp.toPx()))
                }
            }
            // Drawn even with markers hidden, so the point being corrected can always be found.
            points.firstOrNull { it.id == selectedId }?.let { point ->
                val position = viewport.imageToScreen(point.x, point.y)
                drawCircle(Color.Black, SELECTION_RADIUS.toPx(), position, style = Stroke(6.dp.toPx()))
                drawCircle(Color.White, SELECTION_RADIUS.toPx(), position, style = Stroke(3.dp.toPx()))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { view = viewport().transform(center(), Offset.Zero, 1 / ZOOM_STEP) }) {
                Text("−")
            }
            OutlinedButton(onClick = { view = viewport().transform(center(), Offset.Zero, ZOOM_STEP) }) {
                Text("+")
            }
            OutlinedButton(onClick = { view = view.copy(zoom = 1f, pan = Offset.Zero) }) {
                Text(stringResource(R.string.zoom_fit))
            }
        }
    }
}
