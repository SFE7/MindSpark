package com.mindspark.compose.features.media

import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.media.ui.RoomMediaHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasImageActionsTest {

    private class FakeMediaRepo : MediaRepository {
        var bundleToReturn = RoomMediaBundle()
        var uploadCount = 0
        var addCanvasImageCount = 0
        var updateCanvasImageCount = 0
        var deleteCanvasImageCount = 0
        var failUpdate = false

        override suspend fun upload(roomId: String, image: PreparedImage): MediaUploadResponse {
            uploadCount++
            return MediaUploadResponse("m1", roomId, "/api/media/rooms/$roomId/m1", image.mime, image.width, image.height, image.bytes.size.toLong())
        }

        override suspend fun download(roomId: String, mediaId: String): ByteArray = ByteArray(0)

        override suspend fun bundle(roomId: String): RoomMediaBundle = bundleToReturn

        override suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse): IdeaAttachment {
            throw UnsupportedOperationException()
        }

        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {}

        override suspend fun addCanvasImage(
            roomId: String,
            mediaId: String,
            contentType: String,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
            naturalWidth: Int,
            naturalHeight: Int,
            zIndex: Int
        ): CanvasImage {
            addCanvasImageCount++
            return CanvasImage("img-$addCanvasImageCount", roomId, mediaId, contentType, x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), naturalWidth, naturalHeight, zIndex, 1L)
        }

        override suspend fun updateCanvasImage(
            roomId: String,
            imageId: String,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
            zIndex: Int
        ): CanvasImage {
            updateCanvasImageCount++
            if (failUpdate) throw java.io.IOException("network")
            return CanvasImage(imageId, roomId, "m1", "image/png", x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), 240, 180, zIndex, 1L)
        }

        override suspend fun deleteCanvasImage(roomId: String, imageId: String) {
            deleteCanvasImageCount++
        }
    }

    private val fakePreparer = object : ImagePreparer {
        override suspend fun prepare(uriString: String): PrepareResult {
            return PrepareResult.Ready(PreparedImage(byteArrayOf(1, 2, 3), "image/png", 800, 600))
        }
    }

    private fun makeHolder(
        scope: TestScope,
        repo: FakeMediaRepo,
        canEdit: () -> Boolean = { true },
        myId: () -> Long? = { 1L },
        isOwner: () -> Boolean = { false }
    ) = RoomMediaHolder(
        roomId = "r1",
        scope = scope,
        repo = repo,
        preparer = fakePreparer,
        canEditProvider = canEdit,
        myIdProvider = myId,
        isOwnerProvider = isOwner,
        refreshRoom = { true }
    )

    @Test
    fun `16th canvas image upload is blocked with message and no network call`() = runTest {
        val repo = FakeMediaRepo()
        val existing = (1..15).map {
            CanvasImage("img-$it", "r1", "m$it", "image/png", 10.0, 10.0, 240.0, 180.0)
        }
        repo.bundleToReturn = RoomMediaBundle(canvasImages = existing)
        val holder = makeHolder(this, repo)
        holder.load()
        advanceUntilIdle()

        holder.addCanvasImage("content://img")
        advanceUntilIdle()

        assertEquals(0, repo.uploadCount)
        assertEquals(0, repo.addCanvasImageCount)
        assertEquals("Maximum of 15 canvas images reached for this room.", holder.error.value)
    }

    @Test
    fun `eraser tap by non-owner non-uploader shows message and does not delete`() = runTest {
        val repo = FakeMediaRepo()
        val img = CanvasImage("img1", "r1", "m1", "image/png", 10.0, 10.0, 240.0, 180.0, uploadedById = 99L)
        repo.bundleToReturn = RoomMediaBundle(canvasImages = listOf(img))
        val holder = makeHolder(this, repo, myId = { 2L }, isOwner = { false })
        holder.load()
        advanceUntilIdle()

        holder.deleteImage(img)
        advanceUntilIdle()

        assertEquals(0, repo.deleteCanvasImageCount)
        assertEquals("You can only erase your own images.", holder.error.value)
    }

    @Test
    fun `drop sends exactly one PATCH and canEdit false mid-drag discards`() = runTest {
        val repo = FakeMediaRepo()
        val img = CanvasImage("img1", "r1", "m1", "image/png", 10.0, 20.0, 240.0, 180.0, uploadedById = 1L)
        repo.bundleToReturn = RoomMediaBundle(canvasImages = listOf(img))
        var editable = true
        val holder = makeHolder(this, repo, canEdit = { editable })
        holder.load()
        advanceUntilIdle()

        holder.onImageDrag("img1", 100, 150)
        holder.onImageDrop("img1")
        advanceUntilIdle()

        assertEquals(1, repo.updateCanvasImageCount)
        assertEquals(100.0, holder.bundle.value.canvasImages[0].x, 0.001)

        // Now canEdit flips to false mid-drag
        holder.onImageDrag("img1", 200, 250)
        editable = false
        holder.onImageDrop("img1")
        advanceUntilIdle()

        assertEquals(1, repo.updateCanvasImageCount)
        assertEquals(100.0, holder.bundle.value.canvasImages[0].x, 0.001)
    }

    @Test
    fun `sync event for image being dragged does not overwrite its geometry`() = runTest {
        val repo = FakeMediaRepo()
        val img = CanvasImage("img1", "r1", "m1", "image/png", 10.0, 20.0, 240.0, 180.0, uploadedById = 1L)
        repo.bundleToReturn = RoomMediaBundle(canvasImages = listOf(img))
        val holder = makeHolder(this, repo)
        holder.load()
        advanceUntilIdle()

        holder.onImageDrag("img1", 300, 250)
        // Server still has old coords
        holder.load()
        advanceUntilIdle()

        assertEquals(300.0, holder.bundle.value.canvasImages[0].x, 0.001)
        assertEquals(250.0, holder.bundle.value.canvasImages[0].y, 0.001)
        assertNull(holder.error.value)
    }
}
