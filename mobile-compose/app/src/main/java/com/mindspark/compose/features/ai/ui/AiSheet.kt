package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSheet(
    state: AiUiState,
    ideas: List<AiRoomIdea>,
    canEdit: Boolean,
    isOwnIdea: (String) -> Boolean,
    onClose: () -> Unit,
    onSetMode: (AiMode) -> Unit,
    onSetRoomTool: (RoomAiTool) -> Unit,
    onSetIdeaTool: (IdeaAiTool) -> Unit,
    onSelectIdea: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onGenerate: (String, String?, Int) -> Unit,
    onGroup: () -> Unit,
    onSummarize: (String?) -> Unit,
    onCompare: () -> Unit,
    onImprove: (String) -> Unit,
    onActionPlan: (String?) -> Unit,
    onRisks: (String?) -> Unit,
    onRetry: () -> Unit,
    onAddGenerated: (GeneratedIdeaItem) -> Unit,
    onApplyImproved: () -> Unit,
    onAddImprovedAsNew: () -> Unit,
    onViewPlans: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var copiedMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedMsg) { if (copiedMsg != null) { delay(2500L); copiedMsg = null } }
    val resolveTitle = remember(ideas) { { id: String -> ideas.find { it.id == id }?.let { it.title?.ifBlank { null } ?: it.text } ?: id } }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState, containerColor = MsColors.Surface, contentColor = MsColors.Text, modifier = Modifier.fillMaxHeight(0.92f)) {
        Column(modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AiHeader(state.tier, state.usage, onClose)
            copiedMsg?.let { StatusBadge(label = it, kind = StatusBadgeKind.Live) }
            state.error?.let { AiErrorBanner(it, state.retrySeconds, state.loading, onRetry, onViewPlans) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.mode == AiMode.Room, onClick = { onSetMode(AiMode.Room) }, label = { Text("Room (${ideas.size})") })
                FilterChip(selected = state.mode == AiMode.Idea, onClick = { onSetMode(AiMode.Idea) }, label = { Text("Single Idea") })
            }
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.loading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = MsColors.Primary)
                        Column { Text("AI is thinking...", fontSize = 13.sp, color = MsColors.Text); Text("Free tier models may take 3\u20135 seconds", fontSize = 12.sp, color = MsColors.TextMuted) }
                    }
                }
                if (state.mode == AiMode.Room) {
                    AiRoomTools(state, ideas, canEdit, resolveTitle, onSetRoomTool, onToggleCompare, onGenerate, onGroup, onSummarize, onCompare, onAddGenerated) { copiedMsg = it }
                } else {
                    AiIdeaTools(state, ideas, canEdit, isOwnIdea, resolveTitle, onSelectIdea, onSetIdeaTool, onImprove, onActionPlan, onRisks, onApplyImproved, onAddImprovedAsNew) { copiedMsg = it }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
