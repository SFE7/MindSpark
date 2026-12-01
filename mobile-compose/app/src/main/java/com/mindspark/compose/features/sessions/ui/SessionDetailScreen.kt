package com.mindspark.compose.features.sessions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindspark.compose.core.share.ExportSaver
import com.mindspark.compose.features.sessions.logic.SessionReport
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.IdeaExportDto
import com.mindspark.compose.ui.components.CodePill
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun SessionDetailScreen(
    viewModel: SessionDetailViewModel,
    exportSaver: ExportSaver,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val exportedFile by viewModel.exportedFile.collectAsState()
    val exporting by viewModel.exporting.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val deleted by viewModel.deleted.collectAsState()
    var shareMenuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(exportedFile) {
        val file = exportedFile ?: return@LaunchedEffect
        exportSaver.share(file)
        viewModel.exportHandled()
    }

    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MsColors.Text
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete snapshot",
                        tint = MsColors.Coral
                    )
                }
                Box {
                    MsButton(
                        onClick = { shareMenuOpen = true },
                        enabled = !exporting,
                        kind = MsButtonKind.Primary
                    ) {
                        Text(if (exporting) "Exporting..." else "Share ▾")
                    }
                    DropdownMenu(
                        expanded = shareMenuOpen,
                        onDismissRequest = { shareMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Markdown (.md)") },
                            onClick = {
                                shareMenuOpen = false
                                viewModel.export(ExportFormat.md)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("JSON (.json)") },
                            onClick = {
                                shareMenuOpen = false
                                viewModel.export(ExportFormat.json)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("CSV (.csv)") },
                            onClick = {
                                shareMenuOpen = false
                                viewModel.export(ExportFormat.csv)
                            }
                        )
                    }
                }
            }
        }

        if (actionError != null) {
            Text(
                text = actionError.orEmpty(),
                color = MsColors.Error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (confirmDelete) {
            MsDialog(onDismissRequest = { confirmDelete = false }) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Delete snapshot?",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MsFonts.Display,
                        color = MsColors.Text
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "This snapshot will be permanently deleted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        MsButton(
                            onClick = { confirmDelete = false },
                            kind = MsButtonKind.Ghost
                        ) {
                            Text("Cancel")
                        }
                        MsButton(
                            onClick = {
                                confirmDelete = false
                                viewModel.delete()
                            },
                            kind = MsButtonKind.Coral
                        ) {
                            Text("Delete")
                        }
                    }
                }
            }
        }

        when (val state = uiState) {
            is SessionDetailUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MsColors.Primary)
            }
            is SessionDetailUiState.Error -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(state.message, color = MsColors.Error)
                Spacer(modifier = Modifier.height(12.dp))
                MsButton(onClick = { viewModel.load() }, kind = MsButtonKind.Primary) {
                    Text("Retry")
                }
            }
            is SessionDetailUiState.Success -> {
                val detail = state.detail
                val topVoted = remember(detail) { SessionReport.topVotedIdeas(detail) }
                val categories = remember(detail) { SessionReport.groupedCategories(detail) }
                val uncategorized = remember(detail) { SessionReport.uncategorizedIdeas(detail) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "header") {
                        GlassPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = MsFonts.Display,
                                        fontWeight = FontWeight.Bold,
                                        color = MsColors.Text,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CodePill(code = detail.invitationCode)
                                }
                                if (!detail.notes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = detail.notes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MsColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (!detail.aiSummary.isNullOrBlank()) {
                        item(key = "ai-summary") {
                            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "✨ AI Summary & Plan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = MsFonts.Display,
                                        color = MsColors.PrimaryLight
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = detail.aiSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MsColors.Text
                                    )
                                }
                            }
                        }
                    }

                    if (topVoted.isNotEmpty()) {
                        item(key = "top-voted-header") {
                            Text(
                                text = "🏆 Top Voted",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = MsFonts.Display,
                                color = MsColors.Text
                            )
                        }
                        items(topVoted, key = { "top-${it.id}" }) { idea ->
                            ReportIdeaCard(idea)
                        }
                    }

                    categories.forEach { group ->
                        if (group.ideas.isNotEmpty()) {
                            item(key = "cat-${group.id}") {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = MsFonts.Display,
                                    color = MsColors.PrimaryLight
                                )
                            }
                            items(group.ideas, key = { "cat-${group.id}-${it.id}" }) { idea ->
                                ReportIdeaCard(idea)
                            }
                        }
                    }

                    if (uncategorized.isNotEmpty()) {
                        item(key = "uncategorized-header") {
                            Text(
                                text = "Uncategorized",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = MsFonts.Display,
                                color = MsColors.TextSecondary
                            )
                        }
                        items(uncategorized, key = { "uncat-${it.id}" }) { idea ->
                            ReportIdeaCard(idea)
                        }
                    }

                    if (detail.snapshotData.participants.isNotEmpty()) {
                        item(key = "contributors") {
                            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Contributors (${detail.snapshotData.participants.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = MsFonts.Display,
                                        color = MsColors.Text
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = detail.snapshotData.participants.joinToString(", ") { it.displayName },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MsColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportIdeaCard(idea: IdeaExportDto) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = idea.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MsColors.Text,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "▲ ${idea.voteCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MsColors.PrimaryLight
                )
            }
            if (idea.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = idea.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary
                )
            }
            if (idea.comments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                idea.comments.forEach { c ->
                    Text(
                        text = "${c.authorName}: ${c.content}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MsColors.TextMuted
                    )
                }
            }
        }
    }
}
