package com.mindspark.compose.features.media.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.logic.ImageRules
import com.mindspark.compose.features.media.model.IdeaAttachment

@Composable
fun AttachmentStrip(
    roomId: String,
    attachments: List<IdeaAttachment>,
    canEdit: Boolean,
    uploading: Boolean,
    error: String?,
    repo: MediaRepository,
    cache: ImageCache,
    onPickUri: (String) -> Unit,
    onOpenLightbox: (IdeaAttachment) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Attachments (${attachments.size}/${ImageRules.MAX_ATTACHMENTS_PER_IDEA})",
                style = MaterialTheme.typography.labelLarge,
            )
            if (canEdit && attachments.size < ImageRules.MAX_ATTACHMENTS_PER_IDEA) {
                ImagePickerButton(
                    enabled = !uploading,
                    onPicked = onPickUri,
                )
            }
        }
        if (uploading) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (attachments.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(attachments, key = { it.id }) { att ->
                    AuthImage(
                        roomId = roomId,
                        mediaId = att.mediaId,
                        repo = repo,
                        cache = cache,
                        contentDescription = "Attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenLightbox(att) },
                    )
                }
            }
        }
    }
}
