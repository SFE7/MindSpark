package com.mindspark.compose.features.whiteboard.ui

import com.mindspark.compose.ui.theme.MsColors

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.whiteboard.model.Participant
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsFonts

data class ParticipantItem(
    val id: Long,
    val name: String,
    val isOwner: Boolean,
    val isOnline: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParticipantsSheet(
    owner: UserDto?,
    members: List<UserDto>,
    onlineParticipants: List<Participant>,
    isOwner: Boolean,
    onRemoveMember: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val onlineUserIds = onlineParticipants.map { it.userId }.toSet()

    // Combine room members with owner
    val allUsers = mutableMapOf<Long, UserDto>()
    owner?.let { allUsers[it.id] = it }
    members.forEach { allUsers[it.id] = it }

    val participantItems = allUsers.values.map { user ->
        ParticipantItem(
            id = user.id,
            name = user.username.ifEmpty { "User ${user.id}" },
            isOwner = owner?.id == user.id,
            isOnline = onlineUserIds.contains(user.id)
        )
    }.sortedWith(compareByDescending<ParticipantItem> { it.isOwner }.thenBy { it.name })

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Participants (${participantItems.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(participantItems, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Online indicator
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (item.isOnline) MsColors.Mint else MsColors.TextSubtle)
                        )
                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )

                        if (item.isOwner) {
                            StatusBadge(
                                label = "Owner",
                                kind = StatusBadgeKind.Warning,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }

                        // Remove button for owner on non-owners
                        if (isOwner && !item.isOwner) {
                            IconButton(onClick = { onRemoveMember(item.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Remove Member",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
