package com.mindspark.compose.features.sessions.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun SaveSnapshotDialog(
    defaultTitle: String,
    hasAiSummary: Boolean,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, includeAi: Boolean) -> Unit,
) {
    var title by rememberSaveable(defaultTitle) { mutableStateOf(defaultTitle) }
    var notes by rememberSaveable { mutableStateOf("") }
    var includeAi by rememberSaveable(hasAiSummary) { mutableStateOf(hasAiSummary) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MsColors.Text,
        unfocusedTextColor = MsColors.Text,
        focusedBorderColor = MsColors.Primary,
        unfocusedBorderColor = MsColors.Border,
        focusedLabelColor = MsColors.Primary,
        unfocusedLabelColor = MsColors.TextMuted,
        cursorColor = MsColors.Primary,
    )

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = MsColors.SurfaceRaised,
        titleContentColor = MsColors.Text,
        textContentColor = MsColors.Text,
        title = { Text("Save session snapshot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 200) title = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    enabled = !saving,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 2000) notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !saving,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (hasAiSummary) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !saving) { includeAi = !includeAi },
                    ) {
                        Checkbox(
                            checked = includeAi,
                            onCheckedChange = { includeAi = it },
                            enabled = !saving,
                            colors = CheckboxDefaults.colors(
                                checkedColor = MsColors.Primary,
                                uncheckedColor = MsColors.TextMuted,
                                checkmarkColor = MsColors.Bg,
                            ),
                        )
                        Text(
                            text = "Attach latest AI summary",
                            color = MsColors.Text,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, notes, includeAi) },
                enabled = !saving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MsColors.Primary,
                    contentColor = MsColors.Bg,
                ),
            ) {
                Text(if (saving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !saving,
            ) {
                Text("Cancel", color = MsColors.TextMuted)
            }
        },
    )
}
