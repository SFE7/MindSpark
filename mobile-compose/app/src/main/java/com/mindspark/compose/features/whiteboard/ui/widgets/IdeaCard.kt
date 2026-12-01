package com.mindspark.compose.features.whiteboard.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.whiteboard.logic.CARD_HEIGHT
import com.mindspark.compose.features.whiteboard.logic.CARD_WIDTH
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_IDEA_COLOR
import com.mindspark.compose.features.whiteboard.logic.Lock
import com.mindspark.compose.features.whiteboard.logic.defaultIdeaCentre
import com.mindspark.compose.features.whiteboard.logic.ideaCardBorder
import com.mindspark.compose.features.whiteboard.logic.ideaCardFill
import com.mindspark.compose.features.whiteboard.logic.ideaTopLeft
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.ui.theme.MindSparkTheme
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts
import java.util.Locale

@Composable
fun IdeaCard(
    idea: Idea,
    gesturesEnabled: Boolean,
    modifier: Modifier = Modifier,
    tapEnabled: Boolean = gesturesEnabled,
    index: Int = 0,
    lock: Lock? = null,
    attachmentCount: Int = 0,
    myPoolVotes: Int = 0,
    onDrag: ((id: String, delta: Offset) -> Unit)? = null,
    onDrop: ((id: String) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onVote: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null
) {
    val currentIdea by rememberUpdatedState(idea)
    val currentGesturesEnabled by rememberUpdatedState(gesturesEnabled)
    val currentTapEnabled by rememberUpdatedState(tapEnabled)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnCommentClick by rememberUpdatedState(onCommentClick)
    val haptic = LocalHapticFeedback.current

    val center = if (idea.x != null && idea.y != null) {
        Offset(idea.x.toFloat(), idea.y.toFloat())
    } else {
        defaultIdeaCentre(index)
    }

    val topLeft = ideaTopLeft(center.x, center.y)

    val dragModifier = if (gesturesEnabled && onDrag != null) {
        Modifier.pointerInput(idea.id, gesturesEnabled) {
            detectDragGestures(
                onDrag = { change, dragAmount ->
                    if (currentGesturesEnabled && currentOnDrag != null) {
                        change.consume()
                        currentOnDrag?.invoke(currentIdea.id, dragAmount)
                    }
                },
                onDragEnd = {
                    if (currentGesturesEnabled) {
                        currentOnDrop?.invoke(currentIdea.id)
                    }
                },
                onDragCancel = {
                    if (currentGesturesEnabled) {
                        currentOnDrop?.invoke(currentIdea.id)
                    }
                }
            )
        }
    } else {
        Modifier
    }

    val tapModifier = if (tapEnabled && onClick != null) {
        Modifier.pointerInput(idea.id, tapEnabled) {
            detectTapGestures(
                onTap = {
                    if (currentTapEnabled) {
                        currentOnClick?.invoke()
                    }
                }
            )
        }
    } else {
        Modifier
    }

    Card(
        modifier = modifier
            .offset(x = topLeft.x.dp, y = topLeft.y.dp)
            .requiredSize(CARD_WIDTH.dp, CARD_HEIGHT.dp)
            .then(dragModifier)
            .then(tapModifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = ideaCardFill(idea.color)
        ),
        border = if (lock != null) {
            BorderStroke(2.dp, MsColors.Primary)
        } else {
            BorderStroke(1.5.dp, ideaCardBorder(idea.color))
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (idea.category != null || lock != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (idea.category != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MsColors.SurfaceRaised.copy(alpha = 0.85f))
                                .border(1.dp, MsColors.BorderGlass, RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = idea.category.title.uppercase(Locale.ROOT),
                                fontFamily = MsFonts.Mono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                                color = MsColors.PrimaryLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (lock != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MsColors.Primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Held by ${lock.userName}",
                                fontFamily = MsFonts.Body,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
            }

            Text(
                text = idea.title,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 16.sp,
                color = MsColors.Text,
                maxLines = if (idea.category == null && lock == null) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )

            val desc = idea.description ?: idea.text
            if (desc.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    fontFamily = MsFonts.Body,
                    fontSize = 11.sp,
                    color = MsColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val voteShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(voteShape)
                        .background(if (idea.voted) MsColors.Primary else MsColors.SurfaceRaised)
                        .border(
                            1.dp,
                            if (idea.voted) MsColors.Primary else MsColors.BorderGlass,
                            voteShape
                        )
                        .then(
                            if (tapEnabled && onVote != null) Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onVote()
                            } else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "\u25B2 ${idea.voteCount}",
                        fontFamily = MsFonts.Mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (idea.voted) Color.White else MsColors.TextSecondary
                    )
                }

                if (attachmentCount > 0) {
                    Text(
                        text = "\uD83D\uDDBC $attachmentCount",
                        fontFamily = MsFonts.Mono,
                        fontSize = 11.sp,
                        color = MsColors.TextMuted
                    )
                }

                if (myPoolVotes > 0) {
                    Text(
                        text = "\uD83D\uDDF3 $myPoolVotes",
                        fontFamily = MsFonts.Mono,
                        fontSize = 11.sp,
                        color = MsColors.Gold
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Comment,
                    contentDescription = "Comments",
                    tint = MsColors.TextSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .then(
                            if (tapEnabled && currentOnCommentClick != null) Modifier.clickable { currentOnCommentClick?.invoke() }
                            else Modifier
                        )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IdeaCardPreview() {
    MindSparkTheme {
        IdeaCard(
            idea = Idea(
                id = "idea-1",
                title = "Mobile Offline Mode",
                description = "Queue mutations when offline and sync on reconnect.",
                x = 120.0,
                y = 80.0,
                color = DEFAULT_IDEA_COLOR,
                voteCount = 5L,
                voted = true
            ),
            gesturesEnabled = true
        )
    }
}
