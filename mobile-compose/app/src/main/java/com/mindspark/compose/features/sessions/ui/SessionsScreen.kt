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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mindspark.compose.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import com.mindspark.compose.ui.components.CodePill
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun SessionsScreen(
    viewModel: SessionsViewModel,
    onOpenReport: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    var deleteTarget by remember { mutableStateOf<SessionSnapshotSummary?>(null) }

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.sessions_title),
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            color = MsColors.Text
        )
        Spacer(modifier = Modifier.height(12.dp))
        MsTextField(
            value = query,
            onValueChange = { viewModel.setQuery(it) },
            placeholder = "Search sessions by title or room...",
            modifier = Modifier.fillMaxWidth()
        )
        if (actionError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = actionError.orEmpty(),
                color = MsColors.Error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (val state = uiState) {
            is SessionsUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MsColors.Primary)
            }
            is SessionsUiState.Error -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(state.message, color = MsColors.Error)
                Spacer(modifier = Modifier.height(12.dp))
                MsButton(onClick = { viewModel.refresh() }, kind = MsButtonKind.Primary) {
                    Text(stringResource(R.string.action_retry))
                }
            }
            is SessionsUiState.Success -> {
                if (state.snapshots.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                stringResource(R.string.sessions_empty)
                            } else {
                                "No sessions match \"$query\"."
                            },
                            color = MsColors.TextMuted
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(state.snapshots, key = { it.id }) { snapshot ->
                            SessionSnapshotCard(
                                snapshot = snapshot,
                                onOpenReport = { onOpenReport(snapshot.id) },
                                onDelete = { deleteTarget = snapshot }
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        MsDialog(onDismissRequest = { deleteTarget = null }) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Delete snapshot?",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MsFonts.Display,
                    color = MsColors.Text
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Delete \"${target.title}\"? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MsColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    MsButton(
                        onClick = { deleteTarget = null },
                        kind = MsButtonKind.Ghost
                    ) {
                        Text("Cancel")
                    }
                    MsButton(
                        onClick = {
                            viewModel.delete(target.id)
                            deleteTarget = null
                        },
                        kind = MsButtonKind.Coral
                    ) {
                        Text("Delete")
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionSnapshotCard(
    snapshot: SessionSnapshotSummary,
    onOpenReport: () -> Unit,
    onDelete: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.roomName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MsColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CodePill(code = snapshot.invitationCode)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = snapshot.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold,
                    color = MsColors.Text,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (snapshot.hasAiSummary) {
                    StatusBadge(label = "✨ AI", kind = StatusBadgeKind.Info)
                }
            }
            if (!snapshot.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = snapshot.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MsColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${snapshot.ideaCount} ideas · ${snapshot.totalVotes} votes · ${snapshot.categoryCount} categories · ${snapshot.participantCount} people",
                style = MaterialTheme.typography.labelSmall,
                color = MsColors.TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Saved by ${snapshot.savedByName ?: "Member"} · ${snapshot.createdAt.take(10)}",
                style = MaterialTheme.typography.labelSmall,
                color = MsColors.TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MsButton(
                    onClick = onOpenReport,
                    kind = MsButtonKind.Primary
                ) {
                    Text("Open report")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MsColors.Error)
                }
            }
        }
    }
}
