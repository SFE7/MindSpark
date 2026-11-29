package com.mindspark.compose.features.votepool.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun StartPoolDialog(
    onDismiss: () -> Unit,
    onStart: (title: String, votesPerParticipant: Int, allowMultiple: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var votesText by remember { mutableStateOf("3") }
    var allowMultiple by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    MsDialog(onDismissRequest = onDismiss) {
        Text(
            text = "Start Vote Pool",
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MsColors.Text
        )
        Spacer(modifier = Modifier.height(12.dp))

        MsTextField(
            value = title,
            onValueChange = {
                title = it
                error = null
            },
            placeholder = "Pool Title",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        MsTextField(
            value = votesText,
            onValueChange = { raw ->
                votesText = raw.filter { it.isDigit() }.take(2)
            },
            placeholder = "Votes per Participant (1-20)",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Allow multiple votes per idea",
                fontFamily = MsFonts.Body,
                fontSize = 13.sp,
                color = MsColors.TextSecondary
            )
            Switch(
                checked = allowMultiple,
                onCheckedChange = { allowMultiple = it }
            )
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error!!,
                fontFamily = MsFonts.Body,
                fontSize = 12.sp,
                color = MsColors.Error
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            MsButton(
                onClick = onDismiss,
                kind = MsButtonKind.Ghost
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            MsButton(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isBlank()) {
                        error = "Pool title is required."
                        return@MsButton
                    }
                    val votes = votesText.toIntOrNull() ?: 3
                    onStart(trimmed, votes, allowMultiple)
                }
            ) {
                Text("Start")
            }
        }
    }
}
