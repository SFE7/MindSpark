package com.mindspark.compose.core.network

import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.model.parseRoomEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.min
import kotlin.math.pow

enum class ConnectionStatus {
    Disconnected,
    Connected,
    Reconnecting
}

interface WsConnector {
    fun open(url: String, listener: WebSocketListener): WebSocket
}

class OkHttpWsConnector(private val client: OkHttpClient) : WsConnector {
    override fun open(url: String, listener: WebSocketListener): WebSocket {
        val request = Request.Builder().url(url).build()
        return client.newWebSocket(request, listener)
    }
}

class WsService(
    private val env: EnvConfig,
    private val auth: AuthService,
    private val connector: WsConnector,
    private val scope: CoroutineScope
) {
    private val _status = MutableStateFlow(ConnectionStatus.Disconnected)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var currentRoomId: String? = null
    private var eventCallback: ((RoomEvent) -> Unit)? = null
    private var resyncCallback: (suspend () -> Unit)? = null

    private var reconnectAttempts = 0
    private var manualClose = false

    fun connect(roomId: String, onEvent: (RoomEvent) -> Unit) {
        manualClose = false
        currentRoomId = roomId
        eventCallback = onEvent
        reconnectAttempts = 0
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null
        openSocket()
    }

    private fun openSocket() {
        val roomId = currentRoomId ?: return
        val token = auth.validAccessToken() ?: return

        val url = env.wsUrl(roomId, token)
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                activeSocket = webSocket
                _status.value = ConnectionStatus.Connected
                // Step 1: Send client auth message upon open
                webSocket.send("""{"type":"auth","token":"$token"}""")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = parseRoomEvent(text)
                if (event is RoomEvent.AuthSuccess) {
                    reconnectAttempts = 0
                }
                if (event is RoomEvent.Ping) {
                    webSocket.send("""{"type":"pong"}""")
                    return
                }
                if (event != null) {
                    eventCallback?.invoke(event)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(1006, t.message ?: "Connection failure")
            }
        }

        activeSocket = connector.open(url, listener)
    }

    private fun handleDisconnect(code: Int, reason: String) {
        activeSocket = null
        if (manualClose) return

        when (code) {
            4403, 4404 -> {
                // Forbidden or Room Not Found: do not reconnect, notify listener
                _status.value = ConnectionStatus.Disconnected
                eventCallback?.invoke(RoomEvent.SocketClosed(code, reason))
            }
            4401 -> {
                // Token expired / invalid: refresh token and reconnect immediately
                _status.value = ConnectionStatus.Reconnecting
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    val currentToken = auth.validAccessToken()
                    try {
                        auth.refreshAccessToken(currentToken)
                    } catch (_: Exception) {
                        _status.value = ConnectionStatus.Disconnected
                        return@launch
                    }
                    openSocket()
                    resyncCallback?.invoke()
                }
            }
            else -> {
                // Unexpected close or ping timeout: reconnect with backoff capped at 10 seconds
                _status.value = ConnectionStatus.Reconnecting
                val delayMs = calculateBackoff(reconnectAttempts)
                reconnectAttempts++
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    delay(delayMs)
                    openSocket()
                    resyncCallback?.invoke()
                }
            }
        }
    }

    private fun calculateBackoff(attempt: Int): Long {
        // min(10 s, 1 s * 1.5^(n-1))
        val seconds = min(10.0, 1.0 * (1.5.pow(attempt.toDouble())))
        return (seconds * 1000).toLong()
    }

    fun send(json: String) {
        activeSocket?.send(json)
    }

    fun onResync(cb: suspend () -> Unit) {
        resyncCallback = cb
    }

    fun onAppResumed() {
        if (manualClose || currentRoomId == null) return
        activeSocket?.cancel()
        activeSocket = null
        reconnectAttempts = 0
        openSocket()
        scope.launch {
            resyncCallback?.invoke()
        }
    }

    fun close() {
        manualClose = true
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.close(1000, "Normal closure")
        activeSocket = null
        _status.value = ConnectionStatus.Disconnected
    }
}
