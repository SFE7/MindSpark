package com.mindspark.compose.core.network

import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.InMemoryTokenStore
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

class LongClientTest {

    private val server = MockWebServer()
    private lateinit var gateway: FakeAuthGateway
    private lateinit var authService: AuthService
    private lateinit var baseClient: OkHttpClient

    @Before
    fun setUp() {
        server.start()
        gateway = FakeAuthGateway()
        authService = AuthService(gateway, InMemoryTokenStore())
        authService.saveLogin(AuthTokens("a1", "r1", "i1", Long.MAX_VALUE))
        baseClient = buildOkHttp(authService)
            .newBuilder()
            .readTimeout(1, TimeUnit.SECONDS)
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun baseClientTimesOutWhileLongTimeoutClientSucceeds() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("slow-ok")
                .setBodyDelay(2, TimeUnit.SECONDS)
        )
        try {
            baseClient.newCall(Request.Builder().url(server.url("/slow")).build()).execute().use { resp ->
                resp.body?.string()
                fail("Expected SocketTimeoutException on 1s base client")
            }
        } catch (_: SocketTimeoutException) {
            // Expected
        }

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("slow-ok")
                .setBodyDelay(2, TimeUnit.SECONDS)
        )
        val longClient = buildLongTimeoutClient(baseClient, 5)
        longClient.newCall(Request.Builder().url(server.url("/slow")).build()).execute().use { resp ->
            assertEquals(200, resp.code)
            assertEquals("slow-ok", resp.body?.string())
        }
    }

    @Test
    fun longTimeoutClientSharesAuthInterceptorAndRetriesOn401() {
        val longClient = buildLongTimeoutClient(baseClient, 5)
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        longClient.newCall(Request.Builder().url(server.url("/auth")).build()).execute().use { resp ->
            assertTrue(resp.isSuccessful)
            assertEquals("ok", resp.body?.string())
        }

        assertEquals(2, server.requestCount)
        assertEquals("Bearer a1", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer a2", server.takeRequest().getHeader("Authorization"))
        assertEquals(1, gateway.refreshCalls)
    }

    private class FakeAuthGateway : AuthGateway {
        var refreshCalls = 0
        override fun refresh(refreshToken: String): AuthTokens {
            refreshCalls++
            return AuthTokens("a2", "r2", "i2", Long.MAX_VALUE)
        }

        override fun logout(refreshToken: String) {}
    }
}
