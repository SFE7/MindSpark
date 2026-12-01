package com.mindspark.compose.features.notifications.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mindspark.compose.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.notifications.logic.timeAgo
import com.mindspark.compose.features.notifications.model.NotificationItem
import com.mindspark.compose.ui.theme.MsColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    state: NotificationsUiState,
    onDismiss: () -> Unit,
    onMarkAllRead: () -> Unit,
    onItemClick: (NotificationItem) -> Unit,
    onDelete: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text
    ) {
        NotificationsSheetContent(
            state = state,
            onMarkAllRead = onMarkAllRead,
            onItemClick = onItemClick,
            onDelete = onDelete
        )
    }
}

@Composable
fun NotificationsSheetContent(
    state: NotificationsUiState,
    onMarkAllRead: () -> Unit,
    onItemClick: (NotificationItem) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.notifications_title),
                style = MaterialTheme.typography.titleLarge,
                color = MsColors.Text
            )
            if (state.unread > 0) {
                TextButton(onClick = onMarkAllRead) {
                    Text(
                        text = "Mark all read",
                        color = MsColors.Primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            state.loading && state.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MsColors.Primary)
                }
            }
            state.error != null && state.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.Error
                    )
                }
            }
            state.items.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "✨", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.notifications_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MsColors.TextMuted
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(items = state.items, key = { it.id }) { item ->
                        NotificationRow(
                            item = item,
                            onClick = { onItemClick(item) },
                            onDelete = { onDelete(item.id) }
                        )
                        HorizontalDivider(color = MsColors.Border)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (!item.isRead) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MsColors.Primary)
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else {
            Spacer(modifier = Modifier.width(18.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MsColors.Text
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MsColors.TextMuted
            )
            val ago = timeAgo(item.createdAt)
            if (ago.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = ago,
                    style = MaterialTheme.typography.labelSmall,
                    color = MsColors.TextMuted
                )
            }
        }

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Delete notification",
                tint = MsColors.TextMuted
            )
        }
    }
}
