package com.tomasalmeida.tactacounter

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.tomasalmeida.tactacounter.cv.*
import com.tomasalmeida.tactacounter.model.*
import kotlinx.coroutines.launch
import com.tomasalmeida.tactacounter.data.createCaptureUri
import com.tomasalmeida.tactacounter.data.deleteCapture
import com.tomasalmeida.tactacounter.data.loadAndDetect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TactaApp() } }
    }
}

@Composable
private fun TactaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf(ScoreState()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var editingPoint by remember { mutableStateOf<Long?>(null) }
    var addAt by remember { mutableStateOf<Offset?>(null) }
    var captureUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val latestCaptureUri by rememberUpdatedState(captureUri)
    DisposableEffect(context) {
        onDispose { deleteCapture(context, latestCaptureUri) }
    }
    val processPhoto: (android.net.Uri, android.net.Uri?) -> Unit = { uri, newCapture ->
        scope.launch {
            captureUri?.takeIf { it != newCapture }?.let { deleteCapture(context, it) }
            captureUri = newCapture
            loading = true
            error = null
            try {
                val loaded = loadAndDetect(context, uri)
                bitmap = loaded.bitmap
                state = ScoreState(loaded.detection.points.mapIndexed { index, point ->
                    PointMark(index.toLong() + 1, point.x, point.y, point.color)
                })
            } catch (e: Exception) {
                error = e.message ?: "Falha ao processar a foto"
                if (newCapture != null) {
                    deleteCapture(context, newCapture)
                    captureUri = null
                }
            } finally {
                loading = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) processPhoto(uri, null)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = captureUri
        if (saved && uri != null) processPhoto(uri, uri)
        else {
            deleteCapture(context, uri)
            captureUri = null
        }
    }
    val scores = rankScores(state.points)
    Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F1E8)) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Tacta", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF253D35))
            Text("Contador de pontos", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    deleteCapture(context, captureUri)
                    val uri = createCaptureUri(context)
                    captureUri = uri
                    camera.launch(uri)
                }, enabled = !loading) { Text("Tirar foto") }
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !loading) { Text("Escolher foto") }
                if (bitmap != null) {
                    OutlinedButton(onClick = { state = state.undo() }, enabled = state.history.isNotEmpty()) { Text("Desfazer") }
                    OutlinedButton(onClick = {
                        deleteCapture(context, captureUri)
                        captureUri = null
                        bitmap = null
                        state = ScoreState()
                        error = null
                    }, enabled = !loading) { Text("Nova foto") }
                }
            }
            if (loading) { Spacer(Modifier.height(20.dp)); CircularProgressIndicator() }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)) }
            bitmap?.let { image ->
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().weight(.58f).background(Color.White).pointerInput(image, state) {
                    detectTapGestures { tap ->
                        val scale = minOf(size.width / image.width, size.height / image.height)
                        val dx = (size.width - image.width * scale) / 2
                        val dy = (size.height - image.height * scale) / 2
                        val ix = (tap.x - dx) / scale; val iy = (tap.y - dy) / scale
                        if (ix in 0f..image.width.toFloat() && iy in 0f..image.height.toFloat()) {
                            val nearest = state.points.minByOrNull { (it.x - ix) * (it.x - ix) + (it.y - iy) * (it.y - iy) }
                            if (nearest != null && (nearest.x - ix) * (nearest.x - ix) + (nearest.y - iy) * (nearest.y - iy) < (24 / scale) * (24 / scale)) editingPoint = nearest.id
                            else addAt = Offset(ix, iy)
                        }
                    }
                }, contentAlignment = Alignment.Center) {
                    Image(image.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    Canvas(Modifier.fillMaxSize()) {
                        val scale = minOf(size.width / image.width, size.height / image.height)
                        val dx = (size.width - image.width * scale) / 2
                        val dy = (size.height - image.height * scale) / 2
                        state.points.forEach { point ->
                            val c = point.color.rgb
                            drawCircle(Color(c), radius = 5.dp.toPx(), center = Offset(dx + point.x * scale, dy + point.y * scale), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
            editingPoint?.let { id ->
                AlertDialog(onDismissRequest = { editingPoint = null }, title = { Text("Corrigir ponto") },
                    text = { Column { Text("Mudar a cor ou remover este ponto."); TactaColor.entries.forEach { color ->
                        TextButton(onClick = { state = state.recolor(id, color); editingPoint = null }) { Text(color.label, color = Color(color.rgb)) }
                    } } },
                    confirmButton = { TextButton(onClick = { state = state.remove(id); editingPoint = null }) { Text("Remover ponto") } },
                    dismissButton = { TextButton(onClick = { editingPoint = null }) { Text("Fechar") } })
            }
            addAt?.let { at ->
                AlertDialog(onDismissRequest = { addAt = null }, title = { Text("Adicionar ponto") },
                    text = { Column { Text("Escolha a cor do ponto."); TactaColor.entries.forEach { color ->
                        TextButton(onClick = { state = state.add(at.x, at.y, color); addAt = null }) { Text(color.label, color = Color(color.rgb)) }
                    } } }, confirmButton = { TextButton(onClick = { addAt = null }) { Text("Cancelar") } })
            }
            Spacer(Modifier.height(12.dp))
            if (scores.isEmpty()) Text(if (bitmap == null) "Escolha uma foto do jogo para contar os pontos." else "Nenhum ponto detectado. Tente uma foto mais nítida.")
            LazyColumn(Modifier.fillMaxWidth().weight(.32f)) {
                items(scores) { score ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).background(Color(score.color.rgb), CircleShape))
                        Text("  ${score.rank}º  ${score.color.label}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(score.score.toString(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}
