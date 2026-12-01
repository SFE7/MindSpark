package com.mindspark.compose.features.media

import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.media.ui.RoomMediaHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RoomMediaHolderTest {

    private class FakePreparer(var nextResult: PrepareResult) : ImagePreparer {
        override suspend fun prepare(uriString: String): PrepareResult = nextResult
    }

    private class FakeMediaRepo : MediaRepository {
        var bundleToReturn = RoomMediaBundle()
        var uploadCalls = 0
        var addAttachmentCalls = 0
        var deleteAttachmentCalls = 0
        var bundleCalls = 0
        var addAttachmentError: Throwable? = null

        override suspend fun upload(roomId: String, prepared: PreparedImage): MediaUploadResponse {
            uploadCalls++
            return MediaUploadResponse("m-$uploadCalls", roomId, "/u", prepared.mime, prepared.width, prepared.height, prepared.bytes.size.toLong())
        }

        override suspend fun download(roomId: String, mediaId: String): ByteArray = ByteArray(0)

        override suspend fun bundle(roomId: String): RoomMediaBundle {
            bundleCalls++
            return bundleToReturn
        }

        override suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse): IdeaAttachment {
            addAttachmentCalls++
            addAttachmentError?.let { throw it }
            return IdeaAttachment("att-$addAttachmentCalls", roomId, ideaId, upload.mediaId, upload.contentType, upload.width, upload.height, 1L, "sub", "User", null)
        }

        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {
            deleteAttachmentCalls++
        }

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
        ) = throw UnsupportedOperationException()

        override suspend fun updateCanvasImage(
            roomId: String,
            imageId: String,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
            zIndex: Int
        ) = throw UnsupportedOperationException()

        override suspend fun deleteCanvasImage(roomId: String, imageId: String) {}
    }

    private fun attachment(id: String, ideaId: String = "idea-1", uploaderId: Long = 1L) =
        IdeaAttachment(id, "r1", ideaId, "m-$id", "image/jpeg", 100, 100, uploaderId, "sub", "User", null)

    @Test
    fun `gif pick is rejected and makes no upload request`() = runTest {
        val repo = FakeMediaRepo()
        val preparer = FakePreparer(PrepareResult.Rejected("Unsupported image format. Allowed formats: PNG, JPEG, WebP"))
        val holder = RoomMediaHolder(
            roomId = "r1",
            scope = TestScope(StandardTestDispatcher(testScheduler)),
            repo = repo,
            preparer = preparer,
            canEditProvider = { true },
            myIdProvider = { 1L },
            isOwnerProvider = { false },
            refreshRoom = { true },
        )
        holder.attach("idea-1", "content://gif")
        advanceUntilIdle()
        assertEquals(0, repo.uploadCalls)
        assertEquals("Unsupported image format. Allowed formats: PNG, JPEG, WebP", holder.error.value)
    }

    @Test
    fun `fourth attachment is rejected with limit message and no request`() = runTest {
        val repo = FakeMediaRepo().apply {
            bundleToReturn = RoomMediaBundle(
                ideaAttachmentsByIdeaId = mapOf("idea-1" to listOf(attachment("1"), attachment("2"), attachment("3"))),
            )
        }
        val preparer = FakePreparer(PrepareResult.Ready(PreparedImage(byteArrayOf(1), "image/jpeg", 10, 10)))
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { true }, { 1L }, { false }, { true })
        holder.load()
        advanceUntilIdle()
        holder.attach("idea-1", "content://img4")
        advanceUntilIdle()
        assertEquals(0, repo.uploadCalls)
        assertEquals("Maximum 3 images per idea.", holder.error.value)
    }

    @Test
    fun `canEdit false does nothing`() = runTest {
        val repo = FakeMediaRepo()
        val preparer = FakePreparer(PrepareResult.Ready(PreparedImage(byteArrayOf(1), "image/jpeg", 10, 10)))
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { false }, { 1L }, { false }, { true })
        holder.attach("idea-1", "content://img")
        advanceUntilIdle()
        assertEquals(0, repo.uploadCalls)
        assertNull(holder.error.value)
    }

    @Test
    fun `409 with no body code refreshes room once and shows fallback when still open`() = runTest {
        val repo = FakeMediaRepo().apply {
            val body = """{"timestamp":"2026-01-01T00:00:00Z","status":409,"error":"Conflict","path":"/x"}"""
                .toResponseBody("application/json".toMediaType())
            addAttachmentError = HttpException(Response.error<Any>(409, body))
        }
        val preparer = FakePreparer(PrepareResult.Ready(PreparedImage(byteArrayOf(1), "image/jpeg", 10, 10)))
        var refreshCount = 0
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { true }, { 1L }, { false }, {
            refreshCount++
            true
        })
        holder.attach("idea-1", "content://img")
        advanceUntilIdle()
        assertEquals(1, refreshCount)
        assertEquals("Could not add the image. Please try again.", holder.error.value)
    }

    @Test
    fun `two rapid onMediaEvent calls coalesce to at most 2 bundle loads`() = runTest {
        val repo = FakeMediaRepo()
        val preparer = FakePreparer(PrepareResult.Rejected("x"))
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { true }, { 1L }, { false }, { true })
        holder.onMediaEvent()
        holder.onMediaEvent()
        advanceUntilIdle()
        assertTrue(repo.bundleCalls <= 2)
    }

    @Test
    fun `non-owner non-uploader cannot delete`() = runTest {
        val repo = FakeMediaRepo()
        val preparer = FakePreparer(PrepareResult.Rejected("x"))
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { true }, { 99L }, { false }, { true })
        holder.delete(attachment("1", uploaderId = 1L))
        advanceUntilIdle()
        assertEquals(0, repo.deleteAttachmentCalls)
    }

    @Test
    fun `slow sub-pixel drag deltas accumulate and discardActiveGestures rolls back`() = runTest {
        var canEdit = true
        val initial = CanvasImage("img-1", "r1", "m1", "image/png", 10.0, 20.0, 240.0, 180.0, uploadedById = 1L)
        val repo = FakeMediaRepo(bundleResult = RoomMediaBundle(canvasImages = listOf(initial)))
        val preparer = FakePreparer(PrepareResult.Rejected("x"))
        val holder = RoomMediaHolder("r1", TestScope(StandardTestDispatcher(testScheduler)), repo, preparer, { canEdit }, { 1L }, { true }, { true })

        holder.load()
        advanceUntilIdle()

        // 3 slow 0.4f deltas -> 11.2, 21.2 (not truncated to 10, 20)
        repeat(3) {
            holder.onImageDragDelta("img-1", 0.4f, 0.4f)
        }
        val moved = holder.bundle.value.canvasImages.first()
        assertEquals(11.2, moved.x, 0.001)
        assertEquals(21.2, moved.y, 0.001)

        // Room closes mid-gesture -> discardActiveGestures restores snapshot
        canEdit = false
        holder.discardActiveGestures()
        val rolledBack = holder.bundle.value.canvasImages.first()
        assertEquals(10.0, rolledBack.x, 0.001)
        assertEquals(20.0, rolledBack.y, 0.001)
    }
}
