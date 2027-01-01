package com.tomasalmeida.tactacounter

import android.content.ActivityNotFoundException
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.tomasalmeida.tactacounter.ui.ProcessingScreen
import com.tomasalmeida.tactacounter.ui.ResultScreen
import com.tomasalmeida.tactacounter.ui.StartScreen

class MainActivity : ComponentActivity() {
    private val viewModel: TactaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always light, so the system bar icons must stay dark.
        val lightBars = SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(lightBars, lightBars)
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TactaApp(viewModel) } }
    }

    override fun onDestroy() {
        // Only when the player leaves: a recreated activity still needs the file the camera writes.
        if (isFinishing) viewModel.discardPendingCapture()
        super.onDestroy()
    }
}

@Composable
private fun TactaApp(viewModel: TactaViewModel) {
    // Registered outside the screen switch so a result still arrives after recreation.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onPhotoPicked(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        viewModel.onCaptureResult(saved)
    }
    Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F1E8)) {
        val screen = Modifier.safeDrawingPadding()
        val bitmap = viewModel.bitmap
        when {
            bitmap != null -> ResultScreen(
                bitmap = bitmap,
                state = viewModel.score,
                loading = viewModel.loading,
                onAdd = viewModel::add,
                onRecolor = viewModel::recolor,
                onRemove = viewModel::remove,
                onUndo = viewModel::undo,
                onToggleMarkers = viewModel::toggleMarkers,
                onNewPhoto = viewModel::reset,
                showMarkers = viewModel.showMarkers,
                modifier = screen,
            )
            viewModel.loading -> ProcessingScreen(screen)
            else -> StartScreen(
                onTakePhoto = {
                    val uri = viewModel.startCapture()
                    try {
                        camera.launch(uri)
                    } catch (e: ActivityNotFoundException) {
                        viewModel.onCameraUnavailable()
                    }
                },
                onChoosePhoto = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                errorMessage = viewModel.error,
                modifier = screen,
            )
        }
    }
}
