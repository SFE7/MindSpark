package com.mindspark.compose.features.votepool.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun PoolBanner(
    activePool: VotePool?,
    latestClosedPool: VotePool?,
    isOwner: Boolean,
    canEdit: Boolean,
    onStartPoolClick: () -> Unit,
    onViewTalliesClick: () -> Unit,
    onEndPoolClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activePool == null && latestClosedPool == null && !isOwner) return

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(shape)
            .background(MsColors.GlassHeavyBrush)
            .border(1.dp, MsColors.BorderGlass, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        when {
            activePool != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "\uD83D\uDDF3 Vote Pool: ${activePool.title} \u00B7 ${activePool.myVotesRemaining}/${activePool.votesPerParticipant} votes left",
                            fontFamily = MsFonts.Body,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = MsColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!activePool.allowMultipleVotesPerIdea) {
                            Text(
                                text = "Max 1/idea",
                                fontFamily = MsFonts.Mono,
                                fontSize = 10.sp,
                                color = MsColors.Gold
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onViewTalliesClick) {
                            Text(
                                text = "Live Tallies",
                                fontFamily = MsFonts.Body,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MsColors.PrimaryLight
                            )
                        }
                        if (isOwner && canEdit) {
                            TextButton(onClick = onEndPoolClick) {
                                Text(
                                    text = "End Pool",
                                    fontFamily = MsFonts.Body,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = MsColors.Coral
                                )
                            }
                        }
                    }
                }
            }
            latestClosedPool != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "\uD83C\uDFC6 Vote Pool Closed: ${latestClosedPool.title}",
                        fontFamily = MsFonts.Body,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = MsColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onViewTalliesClick) {
                            Text(
                                text = "View Results",
                                fontFamily = MsFonts.Body,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MsColors.PrimaryLight
                            )
                        }
                        if (isOwner && canEdit) {
                            TextButton(onClick = onStartPoolClick) {
                                Text(
                                    text = "New Pool\u2026",
                                    fontFamily = MsFonts.Body,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = MsColors.Gold
                                )
                            }
                        }
                    }
                }
            }
            isOwner && canEdit -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "No active vote pool",
                        fontFamily = MsFonts.Body,
                        fontSize = 12.sp,
                        color = MsColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MsButton(
                        onClick = onStartPoolClick,
                        kind = MsButtonKind.Ghost
                    ) {
                        Text("\uD83D\uDDF3 Start Vote Pool")
                    }
                }
            }
        }
    }
}
