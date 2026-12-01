package com.mindspark.compose.core.network

import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.model.parseRoomEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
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
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val _status = MutableStateFlow(ConnectionStatus.Disconnected)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private var activeSocket: WebSocket? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var currentRoomId: String? = null
    private var eventCallback: ((RoomEvent) -> Unit)? = null
    private var resyncCallback: (suspend () -> Unit)? = null

    @Volatile
    private var generation: Long = 0L
    private var reconnectAttempts = 0
    private var manualClose = false

    fun connect(roomId: String, onEvent: (RoomEvent) -> Unit) {
        manualClose = false
        currentRoomId = roomId
        eventCallback = onEvent
        reconnectAttempts = 0
        connectJob?.cancel()
        connectJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null
        connectJob = scope.launch(ioDispatcher) {
            openSocket()
        }
    }

    @Synchronized
    private fun openSocket() {
        val myGen = ++generation
        if (manualClose) return
        val roomId = currentRoomId ?: return
        val token = auth.validAccessToken() ?: return
        if (manualClose || myGen != generation) return

        val url = env.wsUrl(roomId, token)
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (myGen != generation) return
                activeSocket = webSocket
                _status.value = ConnectionStatus.Connected
                // Step 1: Send client auth message upon open
                val authPayload = buildJsonObject {
                    put("type", "auth")
                    put("token", token)
                }.toString()
                webSocket.send(authPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (myGen != generation) return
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
                if (myGen != generation) return
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (myGen != generation) return
                handleDisconnect(code, reason, myGen)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (myGen != generation) return
                handleDisconnect(1006, t.message ?: "Connection failure", myGen)
            }
        }

        if (manualClose || myGen != generation) return
        activeSocket = connector.open(url, listener)
    }

    private fun handleDisconnect(code: Int, reason: String, myGen: Long) {
        activeSocket = null
        if (manualClose || myGen != generation) return

        when (code) {
            4403, 4404 -> {
                // Forbidden or Room Not Found: do not reconnect, notify listener
                _status.value = ConnectionStatus.Disconnected
                eventCallback?.invoke(RoomEvent.SocketClosed(code, reason))
            }
            4401 -> {
                // Token expired / invalid: refresh token and reconnect; back off on transient IOException
                _status.value = ConnectionStatus.Reconnecting
                reconnectJob?.cancel()
                reconnectJob = scope.launch(ioDispatcher) {
                    val currentToken = auth.validAccessToken()
                    try {
                        auth.refreshAccessToken(currentToken)
                    } catch (_: IOException) {
                        val delayMs = calculateBackoff(reconnectAttempts)
                        reconnectAttempts++
                        delay(delayMs)
                        if (!manualClose && myGen == generation) {
                            openSocket()
                            resyncCallback?.invoke()
                        }
                        return@launch
                    } catch (_: Exception) {
                        _status.value = ConnectionStatus.Disconnected
                        return@launch
                    }
                    if (!manualClose && myGen == generation) {
                        openSocket()
                        resyncCallback?.invoke()
                    }
                }
            }
            else -> {
                // Unexpected close or ping timeout: reconnect with backoff capped at 10 seconds
                _status.value = ConnectionStatus.Reconnecting
                val delayMs = calculateBackoff(reconnectAttempts)
                reconnectAttempts++
                reconnectJob?.cancel()
                reconnectJob = scope.launch(ioDispatcher) {
                    delay(delayMs)
                    if (!manualClose && myGen == generation) {
                        openSocket()
                        resyncCallback?.invoke()
                    }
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
        connectJob?.cancel()
        connectJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null
        reconnectAttempts = 0
        connectJob = scope.launch(ioDispatcher) {
            openSocket()
            resyncCallback?.invoke()
        }
    }

    @Synchronized
    fun close() {
        manualClose = true
        generation++
        connectJob?.cancel()
        connectJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.close(1000, "Normal closure")
        activeSocket = null
        _status.value = ConnectionStatus.Disconnected
    }
}
