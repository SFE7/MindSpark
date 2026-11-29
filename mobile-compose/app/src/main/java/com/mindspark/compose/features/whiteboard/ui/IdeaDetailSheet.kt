package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.votepool.logic.CastCheck
import com.mindspark.compose.features.votepool.logic.VotePoolRules
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.votepool.model.VotePoolStatus
import com.mindspark.compose.features.votepool.ui.PoolVoteStepper
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaDetailSheet(
    idea: Idea,
    canEdit: Boolean,
    isAuthor: Boolean,
    isRoomOwner: Boolean,
    activePool: VotePool?,
    onDismiss: () -> Unit,
    onToggleVote: () -> Unit,
    onPoolAddVote: () -> Unit,
    onPoolRemoveVote: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComments: () -> Unit,
    onAskAi: () -> Unit = {},
    aiEnabled: Boolean = false,
    attachmentsSection: (@Composable () -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            if (idea.category != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MsColors.SurfaceRaised)
                        .border(1.dp, MsColors.BorderGlass, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = idea.category.title.uppercase(Locale.ROOT),
                        fontFamily = MsFonts.Mono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MsColors.PrimaryLight
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = idea.title,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MsColors.Text
            )

            if (idea.author != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "By ${idea.author.username}",
                    fontFamily = MsFonts.Body,
                    fontSize = 12.sp,
                    color = MsColors.TextMuted
                )
            }

            val desc = idea.description ?: idea.text
            if (desc.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = desc,
                    fontFamily = MsFonts.Body,
                    fontSize = 14.sp,
                    color = MsColors.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MsButton(
                    onClick = onToggleVote,
                    enabled = canEdit,
                    kind = if (idea.voted) MsButtonKind.Primary else MsButtonKind.Ghost
                ) {
                    Text("\u25B2 ${idea.voteCount}")
                }

                if (activePool != null && activePool.poolStatus == VotePoolStatus.OPEN) {
                    val myVotes = activePool.myVotesByIdeaId[idea.id] ?: 0
                    val canAdd = VotePoolRules.canCast(activePool, idea.id, canEdit) is CastCheck.Allowed
                    PoolVoteStepper(
                        myVotes = myVotes,
                        canRemove = canEdit && myVotes > 0,
                        canAdd = canAdd,
                        onRemove = onPoolRemoveVote,
                        onAdd = onPoolAddVote
                    )
                }
            }

            if (attachmentsSection != null) {
                Spacer(modifier = Modifier.height(16.dp))
                attachmentsSection()
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MsButton(
                    onClick = onComments,
                    kind = MsButtonKind.Ghost,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("\uD83D\uDCAC Comments")
                }

                MsButton(
                    onClick = onAskAi,
                    enabled = aiEnabled,
                    kind = MsButtonKind.Ghost,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("\u2728 Ask AI")
                }
            }

            if (isAuthor || isRoomOwner) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isAuthor) {
                        MsButton(
                            onClick = onEdit,
                            enabled = canEdit,
                            kind = MsButtonKind.Ghost,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit")
                        }
                    }
                    if (isAuthor || isRoomOwner) {
                        MsButton(
                            onClick = onDelete,
                            enabled = canEdit,
                            kind = MsButtonKind.Coral,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}
