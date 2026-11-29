package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.TokenStore
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.core.network.WsConnector
import com.mindspark.compose.core.network.WsService
import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.votepool.data.VotePoolRepository
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.ui.RoomUiState
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResyncCoverageTest {

    private val testDispatcher = StandardTestDispatcher()

    private class CountingRoomRepo : RoomRepository {
        var getRoomCalls = 0
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String): Room { getRoomCalls++; return Room(id = id, name = "R", invitationCode = "ABC123") }
        override suspend fun renameRoom(id: String, name: String): Room = throw NotImplementedError()
        override suspend fun joinByCode(code: String): Room = throw NotImplementedError()
        override suspend fun reopenRoom(id: String): Room = throw NotImplementedError()
        override suspend fun closeRoom(id: String): Room = throw NotImplementedError()
        override suspend fun openRoom(id: String): Room = throw NotImplementedError()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    private class CountingIdeaRepo : IdeaRepository {
        var listCalls = 0
        var ideas = listOf(Idea(id = "i1", title = "I1", x = 100.0, y = 100.0))
        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> {
            listCalls++; return ideas
        }
        override suspend fun create(roomId: String, payload: IdeaPayload): Idea = throw NotImplementedError()
        override suspend fun update(id: String, payload: IdeaPayload): Idea = throw NotImplementedError()
        override suspend fun delete(id: String) {}
        override suspend fun vote(id: String): Idea = throw NotImplementedError()
        override suspend fun removeVote(id: String): Idea = throw NotImplementedError()
    }

    private class CountingCategoryRepo : CategoryRepository {
        var listCalls = 0
        override suspend fun list(roomId: String): List<Category> { listCalls++; return listOf(Category(1L, "Cat")) }
        override suspend fun create(roomId: String, title: String): Category = throw NotImplementedError()
        override suspend fun rename(id: Long, title: String): Category = throw NotImplementedError()
        override suspend fun delete(id: Long) {}
    }

    private class CountingDrawingRepo : DrawingRepository {
        var listCalls = 0
        var drawings = listOf(DrawingDto(id = "d1", kind = "pen", payload = "[]", offsetX = 0f, offsetY = 0f))
        override suspend fun list(roomId: String): List<DrawingDto> { listCalls++; return drawings }
        override suspend fun create(roomId: String, request: DrawingRequest): DrawingDto = throw NotImplementedError()
        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float): DrawingDto = throw NotImplementedError()
        override suspend fun delete(roomId: String, id: String) {}
    }

    private class CountingPoolRepo : VotePoolRepository {
        var activeCalls = 0
        override suspend fun active(roomId: String, includeLatestClosed: Boolean): VotePool? { activeCalls++; return null }
        override suspend fun create(roomId: String, title: String, votesPerParticipant: Int, allowMultiple: Boolean) = throw NotImplementedError()
        override suspend fun cast(roomId: String, poolId: String, ideaId: String) = throw NotImplementedError()
        override suspend fun remove(roomId: String, poolId: String, ideaId: String) = throw NotImplementedError()
        override suspend fun close(roomId: String, poolId: String) = throw NotImplementedError()
    }

    private class CountingMediaRepo : MediaRepository {
        var bundleCalls = 0
        var bundleToReturn = RoomMediaBundle(
            canvasImages = listOf(CanvasImage("img1", "r1", "m1", "image/jpeg", 50.0, 50.0, 100.0, 100.0, 100, 100, 1, 1L, "sub", "User", null))
        )
        var updateGate: CompletableDeferred<Unit>? = null
        override suspend fun upload(roomId: String, prepared: PreparedImage): MediaUploadResponse = throw NotImplementedError()
        override suspend fun download(roomId: String, mediaId: String): ByteArray = ByteArray(0)
        override suspend fun bundle(roomId: String): RoomMediaBundle { bundleCalls++; return bundleToReturn }
        override suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse) = throw NotImplementedError()
        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {}
        override suspend fun addCanvasImage(roomId: String, mediaId: String, contentType: String, x: Int, y: Int, width: Int, height: Int, naturalWidth: Int, naturalHeight: Int, zIndex: Int) = throw NotImplementedError()
        override suspend fun updateCanvasImage(roomId: String, imageId: String, x: Int, y: Int, width: Int, height: Int, zIndex: Int): CanvasImage {
            updateGate?.await()
            return bundleToReturn.canvasImages.first()
        }
        override suspend fun deleteCanvasImage(roomId: String, imageId: String) {}
    }

    private class DummyPreparer : ImagePreparer {
        override suspend fun prepare(uriString: String) = PrepareResult.Ready(PreparedImage(byteArrayOf(1), "image/jpeg", 10, 10))
    }

    private class InMemoryTokenStore : TokenStore {
        private var tokens: AuthTokens? = AuthTokens("access", "refresh", "id", Long.MAX_VALUE)
        override fun read() = tokens
        override fun save(tokens: AuthTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }

    private class DummyAuthGateway : AuthGateway {
        override fun refresh(refreshToken: String) = AuthTokens("access", "refresh", "id", Long.MAX_VALUE)
        override fun logout(refreshToken: String) {}
    }

    private class FakeWsConnector : WsConnector {
        var listener: WebSocketListener? = null
        override fun open(url: String, listener: WebSocketListener): WebSocket {
            this.listener = listener
            return object : WebSocket {
                override fun request() = okhttp3.Request.Builder().url(url).build()
                override fun queueSize() = 0L
                override fun send(text: String) = true
                override fun send(bytes: okio.ByteString) = true
                override fun close(code: Int, reason: String?) = true
                override fun cancel() {}
            }
        }
    }

    @Before
    fun setUp() { Dispatchers.setMain(testDispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `resync and 15s loop reload ideas drawings categories votePool and media once each`() = runTest {
        val roomRepo = CountingRoomRepo()
        val ideaRepo = CountingIdeaRepo()
        val catRepo = CountingCategoryRepo()
        val drawRepo = CountingDrawingRepo()
        val poolRepo = CountingPoolRepo()
        val mediaRepo = CountingMediaRepo()

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = catRepo,
            drawingRepository = drawRepo,
            votePoolRepository = poolRepo,
            mediaRepository = mediaRepo,
            imagePreparer = DummyPreparer()
        )
        advanceUntilIdle()

        // Reset counters after initial load
        roomRepo.getRoomCalls = 0
        ideaRepo.listCalls = 0
        catRepo.listCalls = 0
        drawRepo.listCalls = 0
        poolRepo.activeCalls = 0
        mediaRepo.bundleCalls = 0

        vm.resync()
        advanceUntilIdle()

        assertEquals(1, roomRepo.getRoomCalls)
        assertEquals(1, ideaRepo.listCalls)
        assertEquals(1, catRepo.listCalls)
        assertEquals(1, drawRepo.listCalls)
        assertEquals(1, poolRepo.activeCalls)
        assertEquals(1, mediaRepo.bundleCalls)

        // 15s sync loop triggers resync
        vm.startLoops()
        advanceTimeBy(15_001L)
        runCurrent()
        vm.stopLoops()

        assertEquals(2, ideaRepo.listCalls)
        assertEquals(2, catRepo.listCalls)
        assertEquals(2, drawRepo.listCalls)
        assertEquals(2, poolRepo.activeCalls)
        assertEquals(2, mediaRepo.bundleCalls)
    }

    @Test
    fun `resync preserves pending PositionGuard positions for ideas drawings and images`() = runTest {
        val roomRepo = CountingRoomRepo()
        val ideaRepo = CountingIdeaRepo()
        val catRepo = CountingCategoryRepo()
        val drawRepo = CountingDrawingRepo()
        val poolRepo = CountingPoolRepo()
        val mediaRepo = CountingMediaRepo().apply {
            updateGate = CompletableDeferred()
        }

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = catRepo,
            drawingRepository = drawRepo,
            votePoolRepository = poolRepo,
            mediaRepository = mediaRepo,
            imagePreparer = DummyPreparer()
        )
        advanceUntilIdle()

        // Register pending moves directly on PositionGuard (simulating in-flight drops)
        vm.positionGuard.registerDrop("idea:i1", 400.0, 250.0)
        vm.positionGuard.registerDrop("drawing:d1", 45.0, 65.0)
        vm.roomMediaHolder!!.onImageDrag("img1", 320, 210)
        vm.roomMediaHolder!!.onImageDrop("img1")
        runCurrent()

        // Server still returns old coordinates during resync
        vm.resync()
        advanceUntilIdle()

        val ready = vm.uiState.value as RoomUiState.Ready
        assertEquals(400.0, ready.canvas.ideas.first().x!!, 0.01)
        assertEquals(250.0, ready.canvas.ideas.first().y!!, 0.01)
        val stroke = ready.canvas.elements.first() as StrokeElement
        assertEquals(45f, stroke.offsetX, 0.01f)
        assertEquals(65f, stroke.offsetY, 0.01f)
        val img = vm.roomMediaHolder!!.bundle.value.canvasImages.first()
        assertEquals(320.0, img.x, 0.01)
        assertEquals(210.0, img.y, 0.01)

        mediaRepo.updateGate?.complete(Unit)
        advanceUntilIdle()
    }
}
