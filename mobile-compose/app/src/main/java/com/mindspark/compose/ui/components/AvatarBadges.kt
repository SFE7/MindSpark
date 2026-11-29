package com.mindspark.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.rooms.logic.avatarBadges
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun AvatarBadges(
    room: Room,
    modifier: Modifier = Modifier
) {
    val badges = avatarBadges(room)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        badges.forEachIndexed { index, text ->
            val isOverflow = index > 0 && text.startsWith("+")
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isOverflow) MsColors.SurfaceRaised else MsColors.Primary.copy(alpha = 0.25f))
                    .border(
                        width = 1.dp,
                        color = if (isOverflow) MsColors.Border else MsColors.Primary.copy(alpha = 0.6f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = if (isOverflow) MsColors.TextSecondary else MsColors.PrimaryLight,
                    fontFamily = MsFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }
    }
}
