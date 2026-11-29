package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.logic.AiCaps
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun AiRoomTools(
    state: AiUiState,
    ideas: List<AiRoomIdea>,
    canEdit: Boolean,
    resolveTitle: (String) -> String,
    onSelectTool: (RoomAiTool) -> Unit,
    onToggleCompare: (String) -> Unit,
    onGenerate: (String, String?, Int) -> Unit,
    onGroup: () -> Unit,
    onSummarize: (String?) -> Unit,
    onCompare: () -> Unit,
    onAddGenerated: (GeneratedIdeaItem) -> Unit,
    onCopied: (String) -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var context by rememberSaveable { mutableStateOf("") }
    var count by rememberSaveable { mutableIntStateOf(AiCaps.GENERATE_DEFAULT_COUNT) }
    var sessionTitle by rememberSaveable { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomAiTool.entries.forEach { tool ->
                FilterChip(selected = state.roomTool == tool, onClick = { onSelectTool(tool) }, label = { Text(tool.name) })
            }
        }
        when (state.roomTool) {
            RoomAiTool.Generate -> {
                GenerateForm(topic, context, count, state.loading, { topic = it }, { context = it }, { count = it }) {
                    onGenerate(topic, context, count)
                }
                state.generateResult?.let { GenerateResult(it, state.added, canEdit, onAddGenerated, onCopied) }
            }
            RoomAiTool.Group -> {
                Text("Available room ideas: ${ideas.size} (min ${AiCaps.GROUP_MIN_IDEAS})", fontSize = 12.sp, color = MsColors.TextSecondary)
                MsButton(onClick = onGroup, enabled = ideas.size >= AiCaps.GROUP_MIN_IDEAS && !state.loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Cluster Ideas Thematically")
                }
                state.groupResult?.let { GroupResult(it, resolveTitle, onCopied) }
            }
            RoomAiTool.Summarize -> {
                MsTextField(value = sessionTitle, onValueChange = { sessionTitle = it }, placeholder = "Session title (optional)", modifier = Modifier.fillMaxWidth())
                MsButton(onClick = { onSummarize(sessionTitle) }, enabled = ideas.size >= AiCaps.SUMMARIZE_MIN_IDEAS && !state.loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Summarize Session (${ideas.size} ideas)")
                }
                state.summarizeResult?.let { SummarizeResult(it, resolveTitle, onCopied) }
            }
            RoomAiTool.Compare -> {
                CompareForm(ideas, state.compareSelected, state.loading, onToggleCompare, onCompare)
                state.compareResult?.let { CompareResult(it, resolveTitle, onCopied) }
            }
        }
    }
}
