package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindspark.compose.features.whiteboard.model.CommentItem
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    ideaId: String,
    ideaTitle: String,
    canEdit: Boolean,
    currentUserId: Long?,
    onDismiss: () -> Unit,
    viewModel: CommentsViewModel = viewModel(
        key = "comments-$ideaId",
        factory = CommentsViewModel.provideFactory(ideaId)
    )
) {
    val uiState by viewModel.uiState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CommentItem?>(null) }
    var editingComment by remember { mutableStateOf<CommentItem?>(null) }
    var editText by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text,
        modifier = Modifier.fillMaxHeight(0.85f).testTag("CommentsSheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Comments",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ideaTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else if (uiState.comments.isEmpty()) {
                    Text(
                        text = "No comments yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MsColors.TextMuted,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.comments, key = { it.id }) { comment ->
                            CommentRow(
                                comment = comment,
                                canEdit = canEdit,
                                currentUserId = currentUserId,
                                onReply = { replyingTo = it },
                                onEdit = {
                                    editingComment = it
                                    editText = it.content
                                },
                                onDelete = { viewModel.delete(it.id) }
                            )

                            // Render indented replies
                            comment.replies.forEach { reply ->
                                Box(modifier = Modifier.padding(start = 24.dp, top = 6.dp)) {
                                    CommentRow(
                                        comment = reply,
                                        canEdit = canEdit,
                                        currentUserId = currentUserId,
                                        onReply = { replyingTo = comment }, // reply to parent thread
                                        onEdit = {
                                            editingComment = reply
                                            editText = reply.content
                                        },
                                        onDelete = { viewModel.delete(reply.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Input row (only when canEdit is true)
            if (canEdit) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column {
                        if (replyingTo != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Replying to ${replyingTo?.author?.username ?: "comment"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { replyingTo = null },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MsTextField(
                                value = inputText,
                                onValueChange = { if (it.length <= 2000) inputText = it },
                                placeholder = if (replyingTo != null) "Write a reply..." else "Add a comment...",
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("CommentInput")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val trimmed = inputText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val parent = replyingTo
                                        if (parent != null) {
                                            viewModel.reply(parent.id, trimmed)
                                            replyingTo = null
                                        } else {
                                            viewModel.add(trimmed)
                                        }
                                        inputText = ""
                                    }
                                },
                                enabled = inputText.trim().isNotEmpty()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Comment Dialog
    if (editingComment != null) {
        MsDialog(onDismissRequest = { editingComment = null }) {
            Text(
                text = "Edit Comment",
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MsColors.Text
            )
            Spacer(modifier = Modifier.height(12.dp))
            MsTextField(
                value = editText,
                onValueChange = { if (it.length <= 2000) editText = it },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                MsButton(
                    onClick = { editingComment = null },
                    kind = MsButtonKind.Ghost
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                MsButton(
                    onClick = {
                        val target = editingComment
                        val trimmed = editText.trim()
                        if (target != null && trimmed.isNotEmpty()) {
                            viewModel.edit(target.id, trimmed)
                        }
                        editingComment = null
                    },
                    enabled = editText.trim().isNotEmpty()
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: CommentItem,
    canEdit: Boolean,
    currentUserId: Long?,
    onReply: (CommentItem) -> Unit,
    onEdit: (CommentItem) -> Unit,
    onDelete: (CommentItem) -> Unit
) {
    val isOwnComment = currentUserId != null && comment.author?.id == currentUserId

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MsColors.SurfaceRaised, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = comment.author?.username ?: "Anonymous",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            if (canEdit && isOwnComment) {
                IconButton(
                    onClick = { onEdit(comment) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit comment", modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { onDelete(comment) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete comment", modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = comment.content.ifEmpty { comment.text },
            style = MaterialTheme.typography.bodyMedium
        )

        if (canEdit) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Reply",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { onReply(comment) }
            )
        }
    }
}
