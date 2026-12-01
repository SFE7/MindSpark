package com.mindspark.compose.features.billing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.billing.model.BillingRecord
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MindSparkTheme
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts
import java.util.Locale

@Composable
fun BillingHistoryItem(
    record: BillingRecord,
    modifier: Modifier = Modifier
) {
    val isPaid = record.status.equals("PAID", ignoreCase = true)
    val amountText = String.format(Locale.US, "$%.2f", record.amountCents / 100.0)

    GlassPanel(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${record.invoiceNumber} · ${record.planCode}",
                    color = MsColors.Text,
                    fontFamily = MsFonts.Mono,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${record.eventType} · ${record.createdAt.take(10)}",
                    color = MsColors.TextMuted,
                    fontFamily = MsFonts.Body,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    color = MsColors.Text,
                    fontFamily = MsFonts.Mono,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusBadge(
                    label = record.status,
                    kind = if (isPaid) StatusBadgeKind.Live else StatusBadgeKind.Offline
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BillingHistoryItemPreview() {
    MindSparkTheme {
        BillingHistoryItem(
            record = BillingRecord(
                id = "inv-1",
                planCode = "PREMIUM",
                amountCents = 1500,
                status = "PAID",
                createdAt = "2026-12-01T10:00:00Z",
                invoiceNumber = "INV-1042",
                eventType = "INVOICE_PAID"
            )
        )
    }
}
