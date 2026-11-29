package com.mindspark.compose.features.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.ai.logic.AiErrorCode
import com.mindspark.compose.features.ai.logic.NormalizedAiError
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun AiErrorBanner(
    error: NormalizedAiError,
    retrySeconds: Int,
    loading: Boolean,
    onRetry: () -> Unit,
    onViewPlans: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val isDailyLimit = error.code == AiErrorCode.DAILY_LIMIT_REACHED
    val bg = if (isDailyLimit) MsColors.WarningBg else MsColors.ErrorBg
    val border = if (isDailyLimit) MsColors.WarningBorder else MsColors.ErrorBorder

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(12.dp),
    ) {
        Text(
            text = error.message,
            fontFamily = MsFonts.Body,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = MsColors.Text,
        )
        if (isDailyLimit) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Upgrade your plan for higher daily AI limits.",
                fontFamily = MsFonts.Body,
                fontSize = 12.sp,
                color = MsColors.TextSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            MsButton(onClick = onViewPlans, kind = MsButtonKind.Primary) {
                Text("View plans")
            }
        } else if (error.canRetry) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val label = if (retrySeconds > 0) "Retry in ${retrySeconds}s" else "Retry Now"
                MsButton(
                    onClick = onRetry,
                    enabled = retrySeconds == 0 && !loading,
                    kind = MsButtonKind.Ghost,
                ) {
                    Text(label)
                }
            }
        }
    }
}
