package com.tomasalmeida.tactacounter.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.tomasalmeida.tactacounter.model.ScoreState
import com.tomasalmeida.tactacounter.model.TactaColor
import com.tomasalmeida.tactacounter.model.rankScores

/** The detected photo, its ranked scores and the correction controls. */
@Composable
fun ResultScreen(
    bitmap: Bitmap,
    state: ScoreState,
    loading: Boolean,
    onAdd: (Float, Float, TactaColor) -> Unit,
    onRecolor: (Long, TactaColor) -> Unit,
    onRemove: (Long) -> Unit,
    onUndo: () -> Unit,
    onToggleMarkers: () -> Unit,
    onNewPhoto: () -> Unit,
    showMarkers: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var editingPoint by remember(bitmap) { mutableStateOf<Long?>(null) }
    var addAt by remember(bitmap) { mutableStateOf<Offset?>(null) }

    val toolbar: @Composable () -> Unit = {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            OutlinedButton(onClick = onUndo, enabled = !loading && state.history.isNotEmpty()) { Text("Desfazer") }
            OutlinedButton(onClick = onToggleMarkers) {
                Text(if (showMarkers) "Ocultar marcadores" else "Mostrar marcadores")
            }
            Button(onClick = onNewPhoto, enabled = !loading) { Text("Nova foto") }
        }
    }
    val photo: @Composable (Modifier) -> Unit = { photoModifier ->
        Box(photoModifier, contentAlignment = Alignment.Center) {
            PhotoCanvas(
                bitmap = bitmap,
                points = state.points,
                showMarkers = showMarkers,
                onImageTap = { if (!loading) addAt = it },
                onPointTap = { if (!loading) editingPoint = it },
                modifier = Modifier.fillMaxSize(),
                selectedId = editingPoint,
            )
            if (loading) CircularProgressIndicator()
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (maxWidth > maxHeight) {
            Row {
                photo(Modifier.weight(1.4f).fillMaxHeight())
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    toolbar()
                    ScoreList(state, Modifier.weight(1f).fillMaxWidth())
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                toolbar()
                photo(Modifier.weight(.65f).fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ScoreList(state, Modifier.weight(.35f).fillMaxWidth())
            }
        }
    }

    editingPoint?.let { id ->
        val current = state.points.firstOrNull { it.id == id } ?: return@let
        AlertDialog(
            onDismissRequest = { editingPoint = null },
            title = { Text("Corrigir ponto") },
            text = {
                Column {
                    Text("Cor atual: ${current.color.label}.")
                    Text("Mudar a cor ou remover este ponto.")
                    ColorPicker({ onRecolor(id, it); editingPoint = null })
                }
            },
            confirmButton = { TextButton(onClick = { onRemove(id); editingPoint = null }) { Text("Remover ponto") } },
            dismissButton = { TextButton(onClick = { editingPoint = null }) { Text("Fechar") } },
        )
    }
    addAt?.let { at ->
        AlertDialog(
            onDismissRequest = { addAt = null },
            title = { Text("Adicionar ponto") },
            text = {
                Column {
                    Text("Escolha a cor do ponto.")
                    ColorPicker({ onAdd(at.x, at.y, it); addAt = null })
                }
            },
            confirmButton = { TextButton(onClick = { addAt = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ScoreList(state: ScoreState, modifier: Modifier) {
    val scores = remember(state.points) { rankScores(state.points) }
    LazyColumn(modifier.testTag("scores")) {
        if (scores.isEmpty()) {
            item { Text("Nenhum ponto detectado. Tente uma foto mais nítida.") }
        }
        items(scores) { score ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).background(Color(score.color.rgb), CircleShape))
                Text(
                    "  ${score.rank}º  ${score.color.label}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(score.score.toString(), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
