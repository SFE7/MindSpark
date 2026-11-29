package com.mindspark.compose.features.votepool.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.votepool.logic.VotePoolRules
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun TalliesDialog(
    pool: VotePool,
    onDismiss: () -> Unit
) {
    val ranked = VotePoolRules.rankedTallies(pool)

    MsDialog(onDismissRequest = onDismiss) {
        Text(
            text = pool.title,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MsColors.Text
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (ranked.isEmpty()) {
            Text(
                text = "No pool votes cast yet.",
                fontFamily = MsFonts.Body,
                fontSize = 13.sp,
                color = MsColors.TextMuted
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
            ) {
                itemsIndexed(ranked, key = { _, item -> item.ideaId }) { index, tally ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "#${index + 1}  ${tally.ideaTitle}",
                            fontFamily = MsFonts.Body,
                            fontSize = 14.sp,
                            color = MsColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${tally.poolVotes}",
                            fontFamily = MsFonts.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MsColors.Gold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            MsButton(onClick = onDismiss, kind = MsButtonKind.Ghost) {
                Text("Close")
            }
        }
    }
}
