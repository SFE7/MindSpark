package com.mindspark.compose.features.sessions.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun SaveExportActions(
    onSaveSnapshot: () -> Unit,
    onExport: (ExportFormat) -> Unit,
) {
    HorizontalDivider(color = MsColors.Border)
    Text(
        text = "Save / Export",
        style = MaterialTheme.typography.labelSmall,
        color = MsColors.TextMuted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    DropdownMenuItem(
        text = { Text("Save session snapshot…", color = MsColors.Text) },
        onClick = onSaveSnapshot,
    )
    DropdownMenuItem(
        text = { Text("Export Markdown", color = MsColors.Text) },
        onClick = { onExport(ExportFormat.md) },
    )
    DropdownMenuItem(
        text = { Text("Export JSON", color = MsColors.Text) },
        onClick = { onExport(ExportFormat.json) },
    )
    DropdownMenuItem(
        text = { Text("Export CSV", color = MsColors.Text) },
        onClick = { onExport(ExportFormat.csv) },
    )
}
