package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.logic.AiCaps
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

private val COUNT_OPTIONS = listOf(3, 5, 8, 10)

@Composable
fun GenerateForm(
    topic: String,
    context: String,
    count: Int,
    loading: Boolean,
    onTopicChange: (String) -> Unit,
    onContextChange: (String) -> Unit,
    onCountChange: (Int) -> Unit,
    onRun: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Brainstorm Topic (${topic.length}/${AiCaps.MAX_TOPIC_CHARS})",
            fontFamily = MsFonts.Body,
            fontSize = 12.sp,
            color = MsColors.TextSecondary,
        )
        MsTextField(
            value = topic,
            onValueChange = { if (it.length <= AiCaps.MAX_TOPIC_CHARS) onTopicChange(it) },
            placeholder = "E.g., Sustainable campus commuting incentives",
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Additional Context (${context.length}/${AiCaps.MAX_TOPIC_CHARS})",
            fontFamily = MsFonts.Body,
            fontSize = 12.sp,
            color = MsColors.TextSecondary,
        )
        MsTextField(
            value = context,
            onValueChange = { if (it.length <= AiCaps.MAX_TOPIC_CHARS) onContextChange(it) },
            placeholder = "E.g., Budget < $10k, university audience",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            COUNT_OPTIONS.forEach { option ->
                FilterChip(
                    selected = count == option,
                    onClick = { onCountChange(option) },
                    label = { Text("$option") },
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        MsButton(
            onClick = onRun,
            enabled = topic.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Generate")
        }
    }
}
