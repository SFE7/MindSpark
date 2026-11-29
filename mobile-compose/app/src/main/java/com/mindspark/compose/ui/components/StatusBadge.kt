package com.mindspark.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

enum class StatusBadgeKind {
    Closed,
    Offline,
    Live,
    Warning,
    Info
}

@Composable
fun StatusBadge(
    label: String,
    kind: StatusBadgeKind = StatusBadgeKind.Info,
    modifier: Modifier = Modifier
) {
    val (tint, bg) = when (kind) {
        StatusBadgeKind.Closed -> MsColors.Error to MsColors.Error.copy(alpha = 0.16f)
        StatusBadgeKind.Offline -> MsColors.Warning to MsColors.Warning.copy(alpha = 0.16f)
        StatusBadgeKind.Live -> MsColors.Mint to MsColors.Mint.copy(alpha = 0.16f)
        StatusBadgeKind.Warning -> MsColors.Gold to MsColors.Gold.copy(alpha = 0.16f)
        StatusBadgeKind.Info -> MsColors.PrimaryLight to MsColors.Primary.copy(alpha = 0.18f)
    }
    val shape = RoundedCornerShape(999.dp)
    Text(
        text = label,
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, tint.copy(alpha = 0.4f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = tint,
        fontFamily = MsFonts.Mono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp
    )
}
