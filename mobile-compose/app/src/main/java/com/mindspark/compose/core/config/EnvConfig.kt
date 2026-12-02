package com.mindspark.compose.core.config

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Manages runtime server endpoint configuration derived from the backend host IP address.
 *
 * Validation Rules:
 * - [hostIp] must be a non-empty, valid LAN IP address.
 * - Disallows `localhost` and `10.0.2.2` to enforce reachable local network IP addresses.
 *
 * Endpoints Built:
 * - [apiUrl]: REST API base URL (`http://<hostIp>:8080`)
 * - [issuer]: Keycloak OpenID Connect issuer URL (`http://<hostIp>:8180/realms/mindspark`)
 * - [webOrigin]: Frontend web origin URL (`http://<hostIp>:4200`)
 * - [wsUrl]: WebSocket connection URL for room realtime synchronization (`ws://<hostIp>:8080/ws/rooms/<roomId>?token=<encodedToken>`)
 *
 * @property hostIp The LAN IP address of the MindSpark backend server.
 */
class EnvConfig(val hostIp: String) {
    init {
        require(hostIp.isNotEmpty() && hostIp != "localhost" && hostIp != "10.0.2.2") {
            "hostIp must be a valid LAN IP address (got: '$hostIp')"
        }
    }

    val apiUrl: String = "http://$hostIp:8080"
    val issuer: String = "http://$hostIp:8180/realms/mindspark"
    val webOrigin: String = "http://$hostIp:4200"

    fun wsUrl(roomId: String, token: String): String {
        val encodedToken = URLEncoder.encode(token, StandardCharsets.UTF_8.toString())
        return "ws://$hostIp:8080/ws/rooms/$roomId?token=$encodedToken"
    }
}
