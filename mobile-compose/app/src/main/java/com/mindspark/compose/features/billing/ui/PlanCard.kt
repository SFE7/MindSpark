package com.mindspark.compose.features.billing.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.billing.logic.PlanAction
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.theme.MindSparkTheme
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun PlanCard(
    plan: Plan,
    action: PlanAction,
    submitting: Boolean,
    onActionClick: (Plan) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrent = action == PlanAction.Current
    val shape = RoundedCornerShape(18.dp)
    val panelModifier = modifier.fillMaxWidth().let {
        if (isCurrent) it.border(1.5.dp, MsColors.Primary, shape) else it
    }

    GlassPanel(modifier = panelModifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.name,
                    color = MsColors.Text,
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "$${plan.priceCents / 100} / month",
                    color = MsColors.Primary,
                    fontFamily = MsFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            val desc = plan.description.ifEmpty { plan.features.joinToString(" • ") }
            if (desc.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = desc,
                    color = MsColors.TextMuted,
                    fontFamily = MsFonts.Body,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${plan.maxRooms} active rooms · ${plan.maxParticipants} participants · ${plan.maxAiCallsPerDay} AI calls / day",
                color = MsColors.Text,
                fontFamily = MsFonts.Body,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(14.dp))
            when (action) {
                PlanAction.Current -> {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Current Plan", fontFamily = MsFonts.Body)
                    }
                }
                PlanAction.Included -> {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Included", fontFamily = MsFonts.Body)
                    }
                }
                PlanAction.Subscribe, PlanAction.Upgrade -> {
                    Button(
                        onClick = { onActionClick(plan) },
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MsColors.Primary,
                            contentColor = MsColors.Bg
                        )
                    ) {
                        Text(
                            text = if (action == PlanAction.Subscribe) "Subscribe" else "Upgrade",
                            fontFamily = MsFonts.Body,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PlanCardPreview() {
    MindSparkTheme {
        PlanCard(
            plan = Plan(
                code = "PREMIUM",
                name = "Premium",
                priceCents = 1500,
                maxRooms = 20,
                maxParticipants = 25,
                description = "Unlimited creativity for growing teams"
            ),
            action = PlanAction.Subscribe,
            submitting = false,
            onActionClick = {}
        )
    }
}
