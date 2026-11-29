package com.mindspark.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.media.ui.AttachmentStrip
import org.junit.Rule
import org.junit.Test

class AttachmentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fakeRepo = object : MediaRepository {
        override suspend fun upload(roomId: String, prepared: PreparedImage) = MediaUploadResponse()
        override suspend fun download(roomId: String, mediaId: String) = ByteArray(0)
        override suspend fun bundle(roomId: String) = RoomMediaBundle()
        override suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse) = IdeaAttachment()
        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {}
    }

    @Test
    fun attachmentStrip_hidesAttachButtonAtThree() {
        val attachments = listOf(
            IdeaAttachment(id = "1", roomId = "r1", ideaId = "i1", mediaId = "m1"),
            IdeaAttachment(id = "2", roomId = "r1", ideaId = "i1", mediaId = "m2"),
            IdeaAttachment(id = "3", roomId = "r1", ideaId = "i1", mediaId = "m3"),
        )
        composeRule.setContent {
            AttachmentStrip(
                roomId = "r1",
                attachments = attachments,
                canEdit = true,
                uploading = false,
                error = null,
                repo = fakeRepo,
                cache = ImageCache(),
                onPickUri = {},
                onOpenLightbox = {},
            )
        }
        composeRule.onNodeWithText("Attachments (3/3)").assertIsDisplayed()
        composeRule.onNodeWithText("Attach image").assertDoesNotExist()
    }
}
