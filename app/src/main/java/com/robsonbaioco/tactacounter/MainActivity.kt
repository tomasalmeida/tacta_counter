package com.robsonbaioco.tactacounter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Bundle
import androidx.exifinterface.media.ExifInterface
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
import com.robsonbaioco.tactacounter.cv.*
import com.robsonbaioco.tactacounter.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            loading = true; error = null
            try {
                val decoded = withContext(Dispatchers.IO) {
                    val bounds = BitmapFactory.Options().also { it.inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        ?: error("Não foi possível abrir a foto")
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
                    val options = BitmapFactory.Options().also { it.inSampleSize = sample; it.inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    var source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                        ?: error("Não foi possível abrir a foto")
                    val exif = context.contentResolver.openInputStream(uri)?.use(::ExifInterface)
                    val matrix = Matrix().apply {
                        postRotate((exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) ?: ExifInterface.ORIENTATION_NORMAL).let { orientation ->
                            when (orientation) {
                                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                                else -> 0f
                            }
                        })
                        if (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) == ExifInterface.ORIENTATION_FLIP_HORIZONTAL) postScale(-1f, 1f)
                    }
                    if (!matrix.isIdentity) source = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                    val factor = minOf(1f, 2400f / maxOf(source.width, source.height))
                    val working = if (factor < 1f) Bitmap.createScaledBitmap(source, (source.width * factor).toInt().coerceAtLeast(1), (source.height * factor).toInt().coerceAtLeast(1), true) else source
                    val pixels = IntArray(working.width * working.height)
                    working.getPixels(pixels, 0, working.width, 0, 0, working.width, working.height)
                    val bytes = ByteArray(pixels.size * 4)
                    pixels.forEachIndexed { i, p -> bytes[i * 4] = (p shr 16).toByte(); bytes[i * 4 + 1] = (p shr 8).toByte(); bytes[i * 4 + 2] = p.toByte(); bytes[i * 4 + 3] = 0xFF.toByte() }
                    val result = detectPoints(RgbaImage(working.width, working.height, bytes))
                    working to result
                }
                bitmap = decoded.first
                state = ScoreState(decoded.second.points.mapIndexed { i, point ->
                    val color = TactaColor.entries.minBy { d -> val delta = kotlin.math.abs(d.hue - point.hue); minOf(delta, 360 - delta) }
                    PointMark(i.toLong() + 1, point.x, point.y, color)
                })
            } catch (e: Exception) { error = e.message ?: "Falha ao processar a foto" }
            finally { loading = false }
        }
    }
    val scores = rankScores(state.points)
    Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F1E8)) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Tacta", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF253D35))
            Text("Contador de pontos", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !loading) { Text("Escolher foto") }
                if (bitmap != null) OutlinedButton(onClick = { state = state.undo() }, enabled = state.history.isNotEmpty()) { Text("Desfazer") }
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
