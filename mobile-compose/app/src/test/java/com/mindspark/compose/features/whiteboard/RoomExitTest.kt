package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.TokenStore
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.core.network.ConnectionStatus
import com.mindspark.compose.core.network.WsConnector
import com.mindspark.compose.core.network.WsService
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.ImagePreparer
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PrepareResult
import com.mindspark.compose.features.media.data.PreparedImage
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
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomExitTest {

    private val testDispatcher = StandardTestDispatcher()

    private class ExitRoomRepo : RoomRepository {
        var heartbeatCalls = 0
        var leaveCalls = 0
        var lastLeaveClientId: String? = null
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String) = Room(id = id, name = "Room", invitationCode = "ABC123")
        override suspend fun renameRoom(id: String, name: String) = throw NotImplementedError()
        override suspend fun joinByCode(code: String) = throw NotImplementedError()
        override suspend fun reopenRoom(id: String) = throw NotImplementedError()
        override suspend fun closeRoom(id: String) = throw NotImplementedError()
        override suspend fun openRoom(id: String) = throw NotImplementedError()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) { heartbeatCalls++ }
        override suspend fun sendLeave(roomId: String, clientId: String) {
            leaveCalls++
            lastLeaveClientId = clientId
        }
    }

    private class EmptyIdeaRepo : IdeaRepository {
        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> = emptyList()
        override suspend fun create(roomId: String, payload: IdeaPayload) = throw NotImplementedError()
        override suspend fun update(id: String, payload: IdeaPayload) = throw NotImplementedError()
        override suspend fun delete(id: String) {}
        override suspend fun vote(id: String) = throw NotImplementedError()
        override suspend fun removeVote(id: String) = throw NotImplementedError()
    }

    private class EmptyCatRepo : CategoryRepository {
        override suspend fun list(roomId: String): List<Category> = emptyList()
        override suspend fun create(roomId: String, title: String) = throw NotImplementedError()
        override suspend fun rename(id: Long, title: String) = throw NotImplementedError()
        override suspend fun delete(id: Long) {}
    }

    private class EmptyDrawRepo : DrawingRepository {
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, request: DrawingRequest) = throw NotImplementedError()
        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float) = throw NotImplementedError()
        override suspend fun delete(roomId: String, id: String) {}
    }

    private class EmptyPoolRepo : VotePoolRepository {
        override suspend fun active(roomId: String, includeLatestClosed: Boolean): VotePool? = null
        override suspend fun create(roomId: String, title: String, votesPerParticipant: Int, allowMultiple: Boolean) = throw NotImplementedError()
        override suspend fun cast(roomId: String, poolId: String, ideaId: String) = throw NotImplementedError()
        override suspend fun remove(roomId: String, poolId: String, ideaId: String) = throw NotImplementedError()
        override suspend fun close(roomId: String, poolId: String) = throw NotImplementedError()
    }

    private class EmptyMediaRepo : MediaRepository {
        override suspend fun upload(roomId: String, prepared: PreparedImage) = throw NotImplementedError()
        override suspend fun download(roomId: String, mediaId: String) = ByteArray(0)
        override suspend fun bundle(roomId: String) = RoomMediaBundle()
        override suspend fun addAttachment(roomId: String, ideaId: String, upload: com.mindspark.compose.features.media.model.MediaUploadResponse) = throw NotImplementedError()
        override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {}
        override suspend fun addCanvasImage(roomId: String, mediaId: String, contentType: String, x: Int, y: Int, width: Int, height: Int, naturalWidth: Int, naturalHeight: Int, zIndex: Int) = throw NotImplementedError()
        override suspend fun updateCanvasImage(roomId: String, imageId: String, x: Int, y: Int, width: Int, height: Int, zIndex: Int) = throw NotImplementedError()
        override suspend fun deleteCanvasImage(roomId: String, imageId: String) {}
    }

    private class DummyPreparer : ImagePreparer {
        override suspend fun prepare(uriString: String) = PrepareResult.Ready(PreparedImage(byteArrayOf(1), "image/jpeg", 10, 10))
    }

    private class FakeTokenStore : TokenStore {
        private var tokens: AuthTokens? = AuthTokens("access", "refresh", "id", Long.MAX_VALUE)
        override fun read() = tokens
        override fun save(tokens: AuthTokens) { this.tokens = tokens }
        override fun clear() { tokens = null }
    }

    private class FakeAuthGateway : AuthGateway {
        override fun refresh(refreshToken: String) = AuthTokens("access", "refresh", "id", Long.MAX_VALUE)
        override fun logout(refreshToken: String) {}
    }

    private class TrackingWsConnector : WsConnector {
        var closedCount = 0
        override fun open(url: String, listener: WebSocketListener): WebSocket {
            return object : WebSocket {
                override fun request() = Request.Builder().url(url).build()
                override fun queueSize() = 0L
                override fun send(text: String) = true
                override fun send(bytes: ByteString) = true
                override fun close(code: Int, reason: String?): Boolean { closedCount++; return true }
                override fun cancel() {}
            }
        }
    }

    @Before
    fun setUp() { Dispatchers.setMain(testDispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `onCleared closes socket sends presence leave clears ImageCache and stops loops`() = runTest {
        val roomRepo = ExitRoomRepo()
        val wsConnector = TrackingWsConnector()
        val authService = AuthService(FakeAuthGateway(), FakeTokenStore())
        val wsService = WsService(EnvConfig("127.0.0.1"), authService, wsConnector, this)
        val imageCache = ImageCache(max = 10)
        val fakeBitmap = object : ImageBitmap {
            override val width: Int = 4
            override val height: Int = 4
            override val config: ImageBitmapConfig = ImageBitmapConfig.Argb8888
            override val colorSpace: androidx.compose.ui.graphics.colorspace.ColorSpace =
                androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb
            override val hasAlpha: Boolean = true
            override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) {}
            override fun prepareToDraw() {}
        }
        imageCache.put("r1", "m1", fakeBitmap)

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCatRepo(),
            drawingRepository = EmptyDrawRepo(),
            wsService = wsService,
            appScope = this,
            votePoolRepository = EmptyPoolRepo(),
            mediaRepository = EmptyMediaRepo(),
            imagePreparer = DummyPreparer(),
            imageCache = imageCache
        )
        advanceUntilIdle()

        // Idempotent startLoops/stopLoops
        vm.startLoops()
        vm.startLoops()
        runCurrent()
        val heartbeatsBeforeExit = roomRepo.heartbeatCalls

        vm.cleanUpForTest()
        advanceUntilIdle()

        assertEquals(1, wsConnector.closedCount)
        assertEquals(ConnectionStatus.Disconnected, wsService.status.value)
        assertEquals(1, roomRepo.leaveCalls)
        assertEquals(vm.clientId, roomRepo.lastLeaveClientId)
        assertNull(imageCache.get("r1", "m1"))

        // Advancing time after onCleared does not fire more heartbeats
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(heartbeatsBeforeExit, roomRepo.heartbeatCalls)
        vm.stopLoops()
        vm.stopLoops()
    }

    @Test
    fun onRemoteEventSocketClosed4403And4404SetExitMessage() = runTest {
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = ExitRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCatRepo(),
            drawingRepository = EmptyDrawRepo(),
            appScope = this,
            votePoolRepository = EmptyPoolRepo(),
            mediaRepository = EmptyMediaRepo(),
            imagePreparer = DummyPreparer(),
        )
        advanceUntilIdle()

        vm.onRemoteEvent(com.mindspark.compose.features.whiteboard.model.RoomEvent.SocketClosed(4403, "Forbidden"))
        assertEquals("You were removed from this room", vm.exitMessage.value)

        vm.exitHandled()
        vm.onRemoteEvent(com.mindspark.compose.features.whiteboard.model.RoomEvent.SocketClosed(4404, "Not Found"))
        assertEquals("This room was deleted", vm.exitMessage.value)
    }
}
