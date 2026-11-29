package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.logic.AiCaps
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun CompareForm(
    ideas: List<AiRoomIdea>,
    selectedIds: List<String>,
    loading: Boolean,
    onToggle: (String) -> Unit,
    onRun: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Selected: ${selectedIds.size}/${AiCaps.COMPARE_MAX_IDEAS} (needs ${AiCaps.COMPARE_MIN_IDEAS}\u2013${AiCaps.COMPARE_MAX_IDEAS})",
            fontFamily = MsFonts.Body,
            fontSize = 12.sp,
            color = MsColors.TextSecondary,
        )
        if (ideas.size < AiCaps.COMPARE_MIN_IDEAS) {
            Text(
                text = "At least 2 ideas are required in the room for comparison.",
                fontSize = 13.sp,
                color = MsColors.TextMuted,
            )
        } else {
            ideas.forEach { idea ->
                val checked = idea.id in selectedIds
                val label = idea.title?.takeIf { it.isNotBlank() } ?: idea.text ?: "Untitled"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(idea.id) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = { onToggle(idea.id) })
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        color = MsColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val validCount = selectedIds.size in AiCaps.COMPARE_MIN_IDEAS..AiCaps.COMPARE_MAX_IDEAS
            MsButton(
                onClick = onRun,
                enabled = validCount && !loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Compare Selected (${selectedIds.size})")
            }
        }
    }
}
