package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun AiHeader(
    tier: String?,
    usage: AiUsageResponse?,
    onClose: () -> Unit,
) {
    val activeTier = tier ?: usage?.tier
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "\u2728 MindSpark AI",
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MsColors.Text,
                )
                if (!activeTier.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val kind = if (activeTier == "PREMIUM") StatusBadgeKind.Warning else StatusBadgeKind.Info
                    StatusBadge(label = activeTier, kind = kind)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (usage != null) {
                    StatusBadge(
                        label = "${usage.remainingToday}/${usage.dailyLimit} left",
                        kind = StatusBadgeKind.Info,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close AI Assistant", tint = MsColors.TextMuted)
                }
            }
        }
        if (usage != null) {
            Text(
                text = "Resets at midnight UTC",
                fontFamily = MsFonts.Body,
                fontSize = 11.sp,
                color = MsColors.TextMuted,
            )
        }
    }
}
