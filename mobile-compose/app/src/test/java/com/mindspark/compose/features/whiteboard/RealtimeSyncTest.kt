package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.TokenStore
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.core.network.ConnectionStatus
import com.mindspark.compose.core.network.WsConnector
import com.mindspark.compose.core.network.WsService
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.Lock
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.ui.RoomUiState
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealtimeSyncTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeWebSocket : WebSocket {
        val sent = mutableListOf<String>()
        var closed = false
        override fun cancel() { closed = true }
        override fun close(code: Int, reason: String?): Boolean { closed = true; return true }
        override fun queueSize(): Long = 0L
        override fun request(): Request = Request.Builder().url("http://dummy").build()
        override fun send(text: String): Boolean { sent.add(text); return true }
        override fun send(bytes: ByteString): Boolean = true
    }

    private class FakeWsConnector(val socket: FakeWebSocket) : WsConnector {
        override fun open(url: String, listener: WebSocketListener): WebSocket {
            val response = Response.Builder()
                .request(Request.Builder().url(url).build())
                .protocol(Protocol.HTTP_1_1)
                .code(101)
                .message("Switching Protocols")
                .build()
            listener.onOpen(socket, response)
            return socket
        }
    }

    private class FakeRoomRepo : RoomRepository {
        var heartbeats = mutableListOf<Pair<String, String>>()
        var leaves = mutableListOf<Pair<String, String>>()
        var room = Room(id = "r1", name = "Test Room", invitationCode = "123", memberCount = 1, member = true, closed = false, offline = false)

        override suspend fun listRooms(): List<Room> = listOf(room)
        override suspend fun getRoom(id: String): Room = room
        override suspend fun createRoom(name: String): Room = room
        override suspend fun joinByCode(code: String): Room = room
        override suspend fun reopenRoom(id: String): Room = room
        override suspend fun renameRoom(id: String, name: String): Room = room
        override suspend fun closeRoom(id: String): Room = room
        override suspend fun openRoom(id: String): Room = room
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(roomId: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) { heartbeats.add(roomId to clientId) }
        override suspend fun sendLeave(roomId: String, clientId: String) { leaves.add(roomId to clientId) }
    }

    private class FakeIdeaRepo : IdeaRepository {
        var listCalls = 0
        var ideas = mutableListOf(Idea(id = "i1", title = "Idea 1", x = 100.0, y = 100.0))
        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> {
            listCalls++
            return ideas
        }
        override suspend fun create(roomId: String, payload: IdeaPayload): Idea = error("unused")
        override suspend fun update(id: String, payload: IdeaPayload): Idea {
            val updated = Idea(id = id, title = payload.title, x = payload.x, y = payload.y)
            ideas = ideas.map { if (it.id == id) updated else it }.toMutableList()
            return updated
        }
        override suspend fun delete(id: String) {}
        override suspend fun vote(id: String): Idea = error("unused")
        override suspend fun removeVote(id: String): Idea = error("unused")
    }

    private class FakeCategoryRepo : CategoryRepository {
        override suspend fun list(roomId: String): List<Category> = emptyList()
        override suspend fun create(roomId: String, title: String): Category = error("unused")
        override suspend fun rename(id: Long, title: String): Category = error("unused")
        override suspend fun delete(id: Long) {}
    }

    private class FakeDrawingRepo : DrawingRepository {
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, req: DrawingRequest): DrawingDto = error("unused")
        override suspend fun move(roomId: String, id: String, dx: Float, dy: Float): DrawingDto = error("unused")
        override suspend fun delete(roomId: String, id: String) {}
    }

    @Test
    fun cardDragThrottledAndSendsFinalMovePlusUnlockOnDrop() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String): AuthTokens = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val roomRepo = FakeRoomRepo()
        val ideaRepo = FakeIdeaRepo()

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            // Drag events in quick succession (<120ms)
            vm.onIdeaDragDelta("i1", 10f, 10f)
            vm.onIdeaDragDelta("i1", 5f, 5f)
            runCurrent()

            val cardMoveMessages = socket.sent.filter { it.contains("\"type\":\"card-move\"") }
            // Throttled: only the first move should be sent immediately
            assertEquals(1, cardMoveMessages.size)

            // Drop sends the final position and unlock
            vm.onIdeaDrop("i1")
            runCurrent()

            assertTrue(socket.sent.any { it.contains("\"type\":\"object-unlock\"") && it.contains("\"id\":\"i1\"") })
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun lockedCardByOtherUserRejectsDrag() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val roomRepo = FakeRoomRepo()
        val ideaRepo = FakeIdeaRepo()

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            // Remote lock by user 2
            vm.onRemoteEvent(RoomEvent.ObjectLocked("card", "i1", userId = 2L, name = "Sarah"))
            runCurrent()

            // Drag attempt should be rejected without sending card-move
            vm.onIdeaDragDelta("i1", 10f, 10f)
            runCurrent()

            val cardMoves = socket.sent.filter { it.contains("\"type\":\"card-move\"") }
            assertTrue(cardMoves.isEmpty())
            assertNotNull(vm.realtime.value.locks["card:i1"])
            assertEquals("Sarah", vm.realtime.value.locks["card:i1"]?.userName)
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun remoteStrokePointsAppearInExposedRealtimeState() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = FakeRoomRepo(),
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            vm.onRemoteEvent(
                RoomEvent.StrokePoints(
                    strokeId = "str-1",
                    userId = 2L,
                    color = "#273b3b",
                    width = 5f,
                    opacity = 1f,
                    points = listOf(listOf(10f, 10f), listOf(20f, 20f))
                )
            )
            runCurrent()

            assertNotNull(vm.realtime.value.liveStrokes["str-1"])
            assertEquals(2, vm.realtime.value.liveStrokes["str-1"]?.points?.size)
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun resyncReloadsListsAndKeepsJustDroppedCardWhereItWas() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val ideaRepo = FakeIdeaRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = FakeRoomRepo(),
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            // Local drop
            vm.onIdeaDragDelta("i1", 50f, 50f)
            vm.onIdeaDrop("i1")
            runCurrent()

            // Late sync arriving with old coordinates
            ideaRepo.ideas = mutableListOf(Idea(id = "i1", title = "Idea 1", x = 100.0, y = 100.0))
            vm.resync()
            runCurrent()

            val readyState = vm.uiState.value as RoomUiState.Ready
            val idea = readyState.canvas.ideas.find { it.id == "i1" }
            assertEquals(150.0, idea?.x ?: 0.0, 0.01)
            assertEquals(150.0, idea?.y ?: 0.0, 0.01)
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun heartbeatSentAtT0AndEveryTenSecondsWithSameClientId() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val roomRepo = FakeRoomRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            assertEquals(1, roomRepo.heartbeats.size)
            val clientId = roomRepo.heartbeats[0].second

            advanceTimeBy(10000)
            runCurrent()
            assertEquals(2, roomRepo.heartbeats.size)
            assertEquals(clientId, roomRepo.heartbeats[1].second)
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun callingStartLoopsTwiceLeavesExactlyOneLoopSet() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val roomRepo = FakeRoomRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        vm.startLoops()
        try {
            runCurrent()

            assertEquals(1, roomRepo.heartbeats.size)
            advanceTimeBy(10000)
            runCurrent()
            assertEquals(2, roomRepo.heartbeats.size)
        } finally {
            vm.stopLoops()
        }
    }

    @Test
    fun onClearedSendsLeaveOnceThroughAppScope() = runTest(testDispatcher) {
        val socket = FakeWebSocket()
        val connector = FakeWsConnector(socket)
        val env = EnvConfig("192.168.1.1")
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String) = error("unused")
                override fun logout(refreshToken: String) {}
            },
            object : TokenStore {
                override fun read(): AuthTokens = AuthTokens("token", "refresh", "idToken", Long.MAX_VALUE)
                override fun save(tokens: AuthTokens) {}
                override fun clear() {}
            }
        )
        val wsService = WsService(env, auth, connector, this)
        val roomRepo = FakeRoomRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            wsService = wsService,
            appScope = this
        )

        vm.startLoops()
        try {
            runCurrent()

            vm.cleanUpForTest() // simulates onCleared
            runCurrent()

            assertEquals(1, roomRepo.leaves.size)
            assertTrue(socket.closed)
        } finally {
            vm.stopLoops()
        }
    }
}
