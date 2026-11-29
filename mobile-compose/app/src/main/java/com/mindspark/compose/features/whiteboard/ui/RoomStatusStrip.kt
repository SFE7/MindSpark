package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.components.CodePill
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun RoomTopBar(
    roomName: String,
    participantCount: Int,
    onBack: () -> Unit,
    onOpenAi: () -> Unit = {},
    onOpenParticipants: () -> Unit,
    modifier: Modifier = Modifier,
    menuContent: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MsColors.GlassHeavyBrush)
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MsColors.Text
            )
        }

        Text(
            text = roomName,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MsColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        IconButton(onClick = onOpenAi) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "AI Assistant",
                tint = MsColors.PrimaryLight
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenParticipants)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = "Participants",
                tint = MsColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = participantCount.toString(),
                fontFamily = MsFonts.Mono,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MsColors.TextSecondary
            )
        }

        menuContent()
    }
}

@Composable
fun RoomStatusStrip(
    invitationCode: String,
    wsConnected: Boolean,
    isClosed: Boolean,
    isOffline: Boolean,
    onCopyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = if (wsConnected) MsColors.Mint else MsColors.Warning
    val connLabel = if (wsConnected) "Connected" else "Reconnecting"
    val pillShape = RoundedCornerShape(999.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .background(MsColors.GlassBrush)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (invitationCode.isNotBlank()) {
            CodePill(code = invitationCode, onClick = onCopyCode)
        }

        Row(
            modifier = Modifier
                .clip(pillShape)
                .background(dotColor.copy(alpha = 0.14f))
                .border(1.dp, dotColor.copy(alpha = 0.35f), pillShape)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = connLabel,
                fontFamily = MsFonts.Body,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = dotColor
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (isClosed) {
            StatusBadge(label = "Closed (read-only)", kind = StatusBadgeKind.Closed)
        } else if (isOffline) {
            StatusBadge(label = "Offline (owner away)", kind = StatusBadgeKind.Offline)
        }
    }
    HorizontalDivider(color = MsColors.BorderSubtle, thickness = 1.dp)
}
