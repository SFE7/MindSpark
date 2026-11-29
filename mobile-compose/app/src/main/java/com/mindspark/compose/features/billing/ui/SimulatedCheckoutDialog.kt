package com.mindspark.compose.features.billing.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts
import java.util.Locale

@Composable
fun SimulatedCheckoutDialog(
    plan: Plan,
    submitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val priceUsd = String.format(Locale.US, "$%.2f / month", plan.priceCents / 100.0)

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = MsColors.SurfaceRaised,
        title = {
            Text(
                text = "Simulated Checkout",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = "${plan.name} — $priceUsd",
                    color = MsColors.Text,
                    fontFamily = MsFonts.Body,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Simulated Card •••• 4242",
                    color = MsColors.TextMuted,
                    fontFamily = MsFonts.Mono,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !submitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MsColors.Primary,
                    contentColor = MsColors.Bg
                )
            ) {
                Text(text = if (submitting) "Processing…" else "Confirm", fontFamily = MsFonts.Body)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text(text = "Cancel", color = MsColors.TextMuted, fontFamily = MsFonts.Body)
            }
        }
    )
}
