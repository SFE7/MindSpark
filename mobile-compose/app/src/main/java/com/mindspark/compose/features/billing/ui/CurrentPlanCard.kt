package com.mindspark.compose.features.billing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.billing.model.SubscriptionMeResponse
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun CurrentPlanCard(
    subscription: SubscriptionMeResponse,
    activeRooms: Int,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPaidActive = subscription.status == "ACTIVE" && subscription.planCode != "FREE"
    val roomLimit = subscription.maxRooms.coerceAtLeast(1)
    val progress = (activeRooms.toFloat() / roomLimit.toFloat()).coerceIn(0f, 1f)

    GlassPanel(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${subscription.planCode} PLAN",
                        color = MsColors.Primary,
                        fontFamily = MsFonts.Mono,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = subscription.planName,
                        color = MsColors.Text,
                        fontFamily = MsFonts.Display,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                StatusBadge(
                    label = subscription.status,
                    kind = if (subscription.status == "ACTIVE") StatusBadgeKind.Live else StatusBadgeKind.Offline
                )
            }

            if (!subscription.currentPeriodEnd.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Renews ${subscription.currentPeriodEnd.take(10)}",
                    color = MsColors.TextMuted,
                    fontFamily = MsFonts.Body,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            MetricRow(
                label = "Active Rooms",
                value = "$activeRooms / ${subscription.maxRooms}"
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MsColors.Primary,
                trackColor = MsColors.SurfaceRaised
            )

            Spacer(modifier = Modifier.height(12.dp))
            MetricRow(
                label = "Participants per room",
                value = "${subscription.maxParticipants}"
            )
            Spacer(modifier = Modifier.height(8.dp))
            MetricRow(
                label = "AI quota",
                value = "${subscription.maxAiCallsPerDay} calls / day"
            )

            if (isPaidActive) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCancelClick) {
                        Text(
                            text = "Cancel subscription",
                            color = MsColors.Error,
                            fontFamily = MsFonts.Body
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = MsColors.TextMuted,
            fontFamily = MsFonts.Body,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            color = MsColors.Text,
            fontFamily = MsFonts.Mono,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
