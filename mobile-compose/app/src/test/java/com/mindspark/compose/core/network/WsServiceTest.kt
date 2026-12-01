package com.mindspark.compose.core.network

import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.TokenStore
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WsServiceTest {

    private class FakeWebSocket(val listener: WebSocketListener) : WebSocket {
        var closed = false
        val sentMessages = mutableListOf<String>()

        override fun cancel() {
            closed = true
        }

        override fun close(code: Int, reason: String?): Boolean {
            closed = true
            listener.onClosed(this, code, reason ?: "")
            return true
        }

        override fun queueSize(): Long = 0L

        override fun request(): okhttp3.Request {
            return okhttp3.Request.Builder().url("http://dummy").build()
        }

        override fun send(text: String): Boolean {
            sentMessages.add(text)
            return true
        }

        override fun send(bytes: ByteString): Boolean = true
    }

    private class FakeWsConnector : WsConnector {
        val openedUrls = mutableListOf<String>()
        val sockets = mutableListOf<FakeWebSocket>()

        override fun open(url: String, listener: WebSocketListener): WebSocket {
            openedUrls.add(url)
            val socket = FakeWebSocket(listener)
            sockets.add(socket)
            // simulate onOpen immediately
            val response = Response.Builder()
                .request(okhttp3.Request.Builder().url(url).build())
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(101)
                .message("Switching Protocols")
                .build()
            listener.onOpen(socket, response)
            return socket
        }
    }

    private class FakeTokenStore(var tokens: AuthTokens? = null) : TokenStore {
        override fun read(): AuthTokens? = tokens
        override fun save(tokens: AuthTokens) {
            this.tokens = tokens
        }
        override fun clear() {
            tokens = null
        }
    }

    private class FakeAuthGateway(var nextTokens: AuthTokens? = null) : AuthGateway {
        var refreshCalls = 0
        override fun refresh(refreshToken: String): AuthTokens {
            refreshCalls++
            if (failWithIo) throw java.io.IOException("offline")
            return nextTokens ?: AuthTokens("refreshed-token", "new-refresh", "id-token", 3600000L)
        }
        var failWithIo = false
        override fun logout(refreshToken: String) {}
    }

    private val env = EnvConfig("192.168.1.100")
    private val fakeStore = FakeTokenStore(
        AuthTokens(accessToken = "token-1", refreshToken = "refresh-1", idToken = "id-1", expiresAtMillis = Long.MAX_VALUE)
    )
    private val fakeGateway = FakeAuthGateway(
        nextTokens = AuthTokens("token-2", "refresh-2", idToken = "id-2", expiresAtMillis = Long.MAX_VALUE)
    )
    private val authService = AuthService(fakeGateway, fakeStore)

    @Test
    fun connectsWithTokenInQueryAndSendsAuthMessage() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))
        val events = mutableListOf<RoomEvent>()

        service.connect("r1") { events.add(it) }
        runCurrent()

        assertEquals(1, connector.openedUrls.size)
        assertTrue(connector.openedUrls[0].contains("/ws/rooms/r1?token=token-1"))

        val socket = connector.sockets[0]
        assertEquals(1, socket.sentMessages.size)
        assertTrue(socket.sentMessages[0].contains("\"type\":\"auth\""))
        assertTrue(socket.sentMessages[0].contains("\"token\":\"token-1\""))
    }

    @Test
    fun serverPingIsAnsweredWithPong() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))

        service.connect("r1") {}
        runCurrent()

        val socket = connector.sockets[0]
        socket.listener.onMessage(socket, """{"type":"ping"}""")
        runCurrent()

        assertTrue(socket.sentMessages.any { it.contains("\"type\":\"pong\"") })
    }

    @Test
    fun close4401RefreshesTokenAndReconnectsWithNewToken() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))

        service.connect("r1") {}
        runCurrent()

        val socket1 = connector.sockets[0]
        socket1.listener.onClosed(socket1, 4401, "Token expired")
        runCurrent()

        assertEquals(1, fakeGateway.refreshCalls)
        assertEquals(2, connector.openedUrls.size)
        assertTrue(connector.openedUrls[1].contains("token=token-2"))
    }

    @Test
    fun close4401WithIOExceptionBacksOffAndReconnectsInsteadOfDisconnecting() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))

        service.connect("r1") {}
        runCurrent()
        assertEquals(ConnectionStatus.Connected, service.status.value)

        fakeGateway.failWithIo = true
        val socket1 = connector.sockets[0]
        socket1.listener.onClosed(socket1, 4401, "Token expired")
        runCurrent()

        assertEquals(ConnectionStatus.Reconnecting, service.status.value)
        assertEquals(1, connector.openedUrls.size)

        fakeGateway.failWithIo = false
        advanceTimeBy(1001)
        runCurrent()

        assertEquals(2, connector.openedUrls.size)
        assertEquals(ConnectionStatus.Connected, service.status.value)
    }

    @Test
    fun close4403And4404EmitSocketClosedAndDoNotReconnect() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))
        val events = mutableListOf<RoomEvent>()

        service.connect("r1") { events.add(it) }
        runCurrent()

        val socket = connector.sockets[0]
        socket.listener.onClosed(socket, 4403, "Forbidden")
        runCurrent()

        val closedEvent = events.filterIsInstance<RoomEvent.SocketClosed>().firstOrNull()
        assertNotNull(closedEvent)
        assertEquals(4403, closedEvent?.code)
        assertEquals(1, connector.openedUrls.size) // No reconnection

        events.clear()
        val connector2 = FakeWsConnector()
        val service2 = WsService(env, authService, connector2, this, StandardTestDispatcher(testScheduler))
        service2.connect("r1") { events.add(it) }
        runCurrent()
        val socket2 = connector2.sockets[0]
        socket2.listener.onClosed(socket2, 4404, "Not Found")
        runCurrent()

        assertEquals(4404, events.filterIsInstance<RoomEvent.SocketClosed>().firstOrNull()?.code)
        assertEquals(1, connector2.openedUrls.size)
    }

    @Test
    fun otherCloseReconnectsWithBackoffCappedAtTenSeconds() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))

        service.connect("r1") {}
        runCurrent()
        assertEquals(1, connector.openedUrls.size)

        // 1st unexpected close: backoff is 1s * 1.5^0 = 1.0s (1000ms)
        val socket1 = connector.sockets[0]
        socket1.listener.onClosed(socket1, 4408, "Ping timeout")
        runCurrent()
        assertEquals(1, connector.openedUrls.size)

        advanceTimeBy(999)
        runCurrent()
        assertEquals(1, connector.openedUrls.size)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(2, connector.openedUrls.size)

        // 2nd close: backoff is 1s * 1.5^1 = 1.5s (1500ms)
        val socket2 = connector.sockets[1]
        socket2.listener.onClosed(socket2, 1006, "Abnormal")
        advanceTimeBy(1499)
        runCurrent()
        assertEquals(2, connector.openedUrls.size)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(3, connector.openedUrls.size)
    }

    @Test
    fun resumeReconnectsAndRunsResyncOnce() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))
        var resyncCount = 0
        service.onResync { resyncCount++ }

        service.connect("r1") {}
        runCurrent()

        service.onAppResumed()
        runCurrent()

        assertEquals(2, connector.openedUrls.size)
        assertEquals(1, resyncCount)
    }

    @Test
    fun malformedFrameIsIgnoredAndStreamStaysOpen() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))
        val events = mutableListOf<RoomEvent>()

        service.connect("r1") { events.add(it) }
        runCurrent()

        val socket = connector.sockets[0]
        socket.listener.onMessage(socket, "NOT JSON!")
        socket.listener.onMessage(socket, """{"type":"unknown-type-xyz"}""")
        runCurrent()

        assertTrue(events.isEmpty())
        assertFalse(socket.closed)
    }

    @Test
    fun closeStopsReconnecting() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))

        service.connect("r1") {}
        runCurrent()

        service.close()
        runCurrent()

        advanceTimeBy(20000)
        runCurrent()

        assertEquals(1, connector.openedUrls.size)
    }

    @Test
    fun parseRoomEventSupportsVotePoolUpdatedAndLowercaseAlias() {
        val json = javaClass.classLoader!!.getResource("fixtures/v2/ws_vote_pool_updated.json")!!.readText()
        val parsed = com.mindspark.compose.features.whiteboard.model.parseRoomEvent(json)
        assertTrue(parsed is RoomEvent.VotePoolUpdated)
        val event = parsed as RoomEvent.VotePoolUpdated
        assertEquals("cccccccc-cccc-cccc-cccc-cccccccccccc", event.poolId)
        assertEquals("OPEN", event.status)

        val alias = com.mindspark.compose.features.whiteboard.model.parseRoomEvent(
            """{"type":"vote-pool-updated","poolId":"p-2","status":"CLOSED"}"""
        )
        assertTrue(alias is RoomEvent.VotePoolUpdated)
        assertEquals("p-2", (alias as RoomEvent.VotePoolUpdated).poolId)
        assertEquals("CLOSED", alias.status)
    }

    @Test
    fun parseRoomEventSupportsMediaChangedAndLowercaseAliases() {
        val addedJson = javaClass.classLoader!!.getResource("fixtures/v2/ws_idea_attachment_added.json")!!.readText()
        val removedJson = javaClass.classLoader!!.getResource("fixtures/v2/ws_idea_attachment_removed.json")!!.readText()

        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent(addedJson) is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent(removedJson) is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"idea-attachment-added"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"idea-attachment-removed"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"CANVAS_IMAGE_ADDED"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"canvas-image-added"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"CANVAS_IMAGE_UPDATED"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"canvas-image-updated"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"CANVAS_IMAGE_DELETED"}""") is RoomEvent.MediaChanged)
        assertTrue(com.mindspark.compose.features.whiteboard.model.parseRoomEvent("""{"type":"canvas-image-deleted"}""") is RoomEvent.MediaChanged)
    }

    @Test
    fun staleSocketCallbacksAfterReconnectOrCloseAreIgnored() = runTest {
        val connector = FakeWsConnector()
        val service = WsService(env, authService, connector, this, StandardTestDispatcher(testScheduler))
        val events = mutableListOf<RoomEvent>()

        service.connect("r1") { events.add(it) }
        runCurrent()
        val staleSocket = connector.sockets[0]

        // Reconnect supersedes staleSocket with a new generation
        service.onAppResumed()
        runCurrent()
        assertEquals(2, connector.sockets.size)
        assertEquals(ConnectionStatus.Connected, service.status.value)

        // Callbacks on staleSocket must be ignored
        staleSocket.listener.onMessage(staleSocket, """{"type":"ping"}""")
        staleSocket.listener.onClosed(staleSocket, 4403, "Forbidden")
        runCurrent()
        assertEquals(ConnectionStatus.Connected, service.status.value)
        assertTrue(events.none { it is RoomEvent.SocketClosed })

        // Close increments generation and cancels pending work
        service.close()
        runCurrent()
        assertEquals(ConnectionStatus.Disconnected, service.status.value)
        connector.sockets[1].listener.onOpen(connector.sockets[1], dummyResponse())
        runCurrent()
        assertEquals(ConnectionStatus.Disconnected, service.status.value)
    }

    private fun dummyResponse(): okhttp3.Response = okhttp3.Response.Builder()
        .request(Request.Builder().url("http://localhost/").build())
        .protocol(okhttp3.Protocol.HTTP_1_1)
        .code(101)
        .message("Switching Protocols")
        .build()
}
