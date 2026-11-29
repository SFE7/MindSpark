package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.whiteboard.logic.RoomBanner as RoomBannerState
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun RoomBannerStrip(
    banner: RoomBannerState,
    modifier: Modifier = Modifier
) {
    when (banner) {
        RoomBannerState.Closed -> RoomBanner(isClosed = true, isOffline = false, isOwner = false, modifier = modifier)
        RoomBannerState.Offline -> RoomBanner(isClosed = false, isOffline = true, isOwner = false, modifier = modifier)
        RoomBannerState.None -> Unit
    }
}

@Composable
fun RoomBanner(
    isClosed: Boolean,
    isOffline: Boolean,
    isOwner: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isClosed && !isOffline) return

    val (bg, border, textColor) = if (isClosed) {
        Triple(MsColors.ErrorBg, MsColors.ErrorBorder, MsColors.Coral)
    } else {
        Triple(MsColors.WarningBg, MsColors.WarningBorder, MsColors.Warning)
    }

    val message = when {
        isClosed -> "Closed (read-only)"
        isOffline -> "Room offline: the owner has left"
        else -> ""
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .border(1.dp, border)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isClosed) {
            StatusBadge(label = message, kind = StatusBadgeKind.Closed)
        } else {
            Text(
                text = message,
                fontFamily = MsFonts.Body,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }
    }
}
