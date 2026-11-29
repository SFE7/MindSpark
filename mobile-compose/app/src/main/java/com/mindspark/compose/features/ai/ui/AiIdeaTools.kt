package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors

@Composable
fun AiIdeaTools(
    state: AiUiState,
    ideas: List<AiRoomIdea>,
    canEdit: Boolean,
    isOwnIdea: (String) -> Boolean,
    resolveTitle: (String) -> String,
    onSelectIdea: (String) -> Unit,
    onSelectTool: (IdeaAiTool) -> Unit,
    onImprove: (String) -> Unit,
    onActionPlan: (String?) -> Unit,
    onRisks: (String?) -> Unit,
    onApplyImproved: () -> Unit,
    onAddImprovedAsNew: () -> Unit,
    onCopied: (String) -> Unit,
) {
    var improveMode by rememberSaveable { mutableStateOf("improve") }
    var goal by rememberSaveable { mutableStateOf("") }
    var risksContext by rememberSaveable { mutableStateOf("") }
    val current = ideas.find { it.id == state.selectedIdeaId }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ideas.isEmpty()) {
            Text("No ideas available in this room.", fontSize = 13.sp, color = MsColors.TextMuted)
        } else {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ideas.forEach { idea ->
                    FilterChip(selected = idea.id == state.selectedIdeaId, onClick = { onSelectIdea(idea.id) }, label = { Text(resolveTitle(idea.id)) })
                }
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IdeaAiTool.entries.forEach { tool ->
                val label = if (tool == IdeaAiTool.ActionPlan) "Action plan" else tool.name
                FilterChip(selected = state.ideaTool == tool, onClick = { onSelectTool(tool) }, label = { Text(label) })
            }
        }
        if (current != null) {
            when (state.ideaTool) {
                IdeaAiTool.Improve -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = improveMode == "improve", onClick = { improveMode = "improve" }, label = { Text("Clarify & Polish") })
                        FilterChip(selected = improveMode == "expand", onClick = { improveMode = "expand" }, label = { Text("Expand Details") })
                    }
                    MsButton(onClick = { onImprove(improveMode) }, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) { Text("Improve Idea") }
                    state.improveResult?.let {
                        ImproveResult(it, canEdit, isOwnIdea(current.id), state.improveApplied, state.improveAddedAsNew, onApplyImproved, onAddImprovedAsNew, onCopied)
                    }
                }
                IdeaAiTool.ActionPlan -> {
                    MsTextField(value = goal, onValueChange = { goal = it }, placeholder = "Target goal / milestone (optional)", modifier = Modifier.fillMaxWidth())
                    MsButton(onClick = { onActionPlan(goal) }, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) { Text("Generate Action Plan") }
                    state.actionPlanResult?.let { ActionPlanResult(it, resolveTitle, onCopied) }
                }
                IdeaAiTool.Risks -> {
                    MsTextField(value = risksContext, onValueChange = { risksContext = it }, placeholder = "Context / constraints (optional)", modifier = Modifier.fillMaxWidth())
                    MsButton(onClick = { onRisks(risksContext) }, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) { Text("Analyze Risks & Mitigations") }
                    state.risksResult?.let { RisksResult(it, onCopied) }
                }
            }
        }
    }
}
