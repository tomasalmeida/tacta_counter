package com.tomasalmeida.tactacounter.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.tomasalmeida.tactacounter.model.TactaColor

/** The six Tacta colors, two per row; scrolls when a dialog is too short for all of them. */
@Composable
fun ColorPicker(onPick: (TactaColor) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        TactaColor.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { color ->
                    TextButton(onClick = { onPick(color) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(color.nameRes), color = Color(color.rgb))
                    }
                }
            }
        }
    }
}
