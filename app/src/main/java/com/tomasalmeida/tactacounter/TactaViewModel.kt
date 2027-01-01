package com.tomasalmeida.tactacounter

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.tomasalmeida.tactacounter.data.createCaptureUri
import com.tomasalmeida.tactacounter.data.deleteAllCaptures
import com.tomasalmeida.tactacounter.data.deleteCapture
import com.tomasalmeida.tactacounter.data.loadAndDetect
import com.tomasalmeida.tactacounter.model.PointMark
import com.tomasalmeida.tactacounter.model.ScoreState
import com.tomasalmeida.tactacounter.model.TactaColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val PENDING_CAPTURE = "pendingCapture"

/**
 * Holds the photo and corrections in memory across activity recreation. Only the URI of a capture
 * the camera has not returned yet goes into saved instance state, so the result can still be read.
 */
class TactaViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    var bitmap by mutableStateOf<Bitmap?>(null)
        private set
    var score by mutableStateOf(ScoreState())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var showMarkers by mutableStateOf(true)
        private set

    private var pendingCapture: Uri?
        get() = savedState.get<String>(PENDING_CAPTURE)?.let(Uri::parse)
        set(value) {
            savedState[PENDING_CAPTURE] = value?.toString()
        }

    init {
        // Without a pending capture, any file still there was left by a process that was killed.
        if (pendingCapture == null) deleteAllCaptures(application)
    }

    /** Returns the file the camera should write to. */
    fun startCapture(): Uri {
        discardPendingCapture()
        error = null
        return createCaptureUri(getApplication()).also { pendingCapture = it }
    }

    fun onCaptureResult(saved: Boolean) {
        val uri = pendingCapture ?: return
        pendingCapture = null
        if (saved) load(uri, capture = uri) else deleteCapture(getApplication(), uri)
    }

    fun onCameraUnavailable() {
        discardPendingCapture()
        error = "Nenhum aplicativo de câmera disponível"
    }

    fun discardPendingCapture() {
        deleteCapture(getApplication(), pendingCapture)
        pendingCapture = null
    }

    fun onPhotoPicked(uri: Uri) = load(uri, capture = null)

    fun add(x: Float, y: Float, color: TactaColor) {
        score = score.add(x, y, color)
    }

    fun recolor(id: Long, color: TactaColor) {
        score = score.recolor(id, color)
    }

    fun remove(id: Long) {
        score = score.remove(id)
    }

    fun undo() {
        score = score.undo()
    }

    fun toggleMarkers() {
        showMarkers = !showMarkers
    }

    fun reset() {
        bitmap = null
        score = ScoreState()
        error = null
        showMarkers = true
    }

    private fun load(uri: Uri, capture: Uri?) {
        reset()
        loading = true
        viewModelScope.launch {
            try {
                val loaded = loadAndDetect(getApplication(), uri)
                score = ScoreState(loaded.detection.points.mapIndexed { index, point ->
                    PointMark(index.toLong() + 1, point.x, point.y, point.color)
                })
                bitmap = loaded.bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Falha ao processar a foto"
            } finally {
                // The decoded bitmap is all that is needed, so the camera file goes right away.
                deleteCapture(getApplication(), capture)
                loading = false
            }
        }
    }
}
