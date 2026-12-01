package com.mindspark.compose.features.rooms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.logic.roomIconIndex
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.ui.components.AvatarBadges
import com.mindspark.compose.ui.components.CodePill
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MindSparkTheme
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun RoomCard(
    room: Room,
    index: Int,
    currentUserId: Long?,
    onOpen: () -> Unit,
    onCopyCode: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOwner = currentUserId != null && room.owner?.id == currentUserId
    val iconGlyph = when (roomIconIndex(index)) {
        0 -> "💡"
        1 -> "📊"
        else -> "💻"
    }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MsColors.SurfaceRaised)
                        .border(1.dp, MsColors.Border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = iconGlyph, fontSize = 18.sp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.name,
                        color = MsColors.Text,
                        fontFamily = MsFonts.Display,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isOwner) "Owner" else "Member",
                        color = MsColors.TextMuted,
                        fontFamily = MsFonts.Body,
                        fontSize = 12.sp
                    )
                }

                if (room.closed) {
                    StatusBadge(label = "Closed", kind = StatusBadgeKind.Closed)
                }

                if (isOwner) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete room",
                            tint = MsColors.TextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CodePill(code = room.invitationCode, onClick = onCopyCode)
                AvatarBadges(room = room)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RoomCardPreview() {
    MindSparkTheme {
        RoomCard(
            room = Room(
                id = "room-1",
                name = "Q4 Product Brainstorm",
                invitationCode = "SPARK1",
                owner = UserDto(id = 1L, username = "ilyes", email = "ilyes@mindspark.app"),
                memberCount = 4,
                member = true
            ),
            index = 0,
            currentUserId = 1L,
            onOpen = {},
            onCopyCode = {},
            onDelete = {}
        )
    }
}
