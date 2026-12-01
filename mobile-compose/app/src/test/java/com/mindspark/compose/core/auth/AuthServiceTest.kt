package com.mindspark.compose.core.auth

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

class AuthServiceTest {

    private lateinit var gateway: FakeGateway
    private lateinit var store: InMemoryTokenStore
    private lateinit var service: AuthService

    @Before
    fun setup() {
        gateway = FakeGateway()
        store = InMemoryTokenStore()
        service = AuthService(gateway, store, clock = { 0L })
    }

    @Test fun saveLoginStoresTokens() {
        service.saveLogin(tokens("a1"))
        assertEquals("a1", store.read()!!.accessToken)
    }

    @Test fun secondRefreshWithSameFailedTokenDoesNotCallGatewayAgain() {
        service.saveLogin(tokens("a1"))
        val first = service.refreshAccessToken("a1")   // gateway returns a2
        val second = service.refreshAccessToken("a1")  // already refreshed; skip gateway
        assertEquals("a2", first)
        assertEquals("a2", second)
        assertEquals(1, gateway.refreshCalls)
    }

    @Test fun refreshRejectionClearsStoreAndThrowsSessionExpired() {
        gateway.rejectRefresh = true
        service.saveLogin(tokens("a1"))
        assertThrows(SessionExpired::class.java) { service.refreshAccessToken("a1") }
        assertNull(store.read())
        assertTrue(service.sessionExpired.value)
    }

    @Test fun refreshIOExceptionPreservesStoreAndDoesNotExpireSession() {
        gateway.failRefresh = true
        service.saveLogin(tokens("a1"))
        assertThrows(IOException::class.java) { service.refreshAccessToken("a1") }
        assertEquals("a1", store.read()?.accessToken)
        assertFalse(service.sessionExpired.value)
    }

    @Test fun refreshTransient5xxPreservesStoreAndDoesNotExpireSession() {
        gateway.transientRefresh = true
        service.saveLogin(tokens("a1"))
        assertThrows(TransientAuthException::class.java) { service.refreshAccessToken("a1") }
        assertEquals("a1", store.read()?.accessToken)
        assertFalse(service.sessionExpired.value)
    }

    @Test fun validAccessTokenReturnsStaleTokenOnIOException() {
        gateway.failRefresh = true
        val expiry = 60_000L
        val svc = AuthService(gateway, store, clock = { expiry - 10_000L })
        svc.saveLogin(AuthTokens("a1", "r1", "i1", expiry))
        val token = svc.validAccessToken()
        assertEquals("a1", token)
        assertFalse(svc.sessionExpired.value)
    }

    @Test fun forceRefreshAccessTokenRefreshesAndHandlesErrors() {
        service.saveLogin(tokens("a1"))
        assertTrue(service.forceRefreshAccessToken())
        assertEquals("a2", store.read()?.accessToken)

        gateway.failRefresh = true
        assertFalse(service.forceRefreshAccessToken())
        assertEquals("a2", store.read()?.accessToken)
        assertFalse(service.sessionExpired.value)

        gateway.failRefresh = false
        gateway.rejectRefresh = true
        assertFalse(service.forceRefreshAccessToken())
        assertNull(store.read())
        assertTrue(service.sessionExpired.value)
    }

    @Test fun validAccessTokenRefreshesWhenExpiringSoon() {
        // token expires at 60_000 ms; clock returns 50_000 ms → expiring in 10 s (< 30 s threshold)
        val expiry = 60_000L
        val soonExpiring = AuthTokens("a1", "r1", "i1", expiry)
        val svc = AuthService(gateway, store, clock = { expiry - 10_000L })
        svc.saveLogin(soonExpiring)
        val token = svc.validAccessToken()
        assertEquals("a2", token)
        assertEquals(1, gateway.refreshCalls)
    }

    // ── helpers ──────────────────────────────────────────────────────────────
    private fun tokens(access: String) =
        AuthTokens(access, "r1", "i1", Long.MAX_VALUE)
}

// ── Fakes (reused by OkHttpAuthGatewayTest and later tasks) ─────────────────

class FakeGateway : AuthGateway {
    var refreshCalls = 0
    var failRefresh = false
    var rejectRefresh = false
    var transientRefresh = false

    override fun refresh(refreshToken: String): AuthTokens {
        refreshCalls++
        if (rejectRefresh) throw AuthRejectedException("invalid_grant")
        if (transientRefresh) throw TransientAuthException("503")
        if (failRefresh) throw IOException("network error")
        return AuthTokens("a2", "r2", "i2", Long.MAX_VALUE)
    }

    override fun logout(refreshToken: String) { /* no-op */ }
}

class InMemoryTokenStore : TokenStore {
    private var stored: AuthTokens? = null
    override fun read(): AuthTokens? = stored
    override fun save(t: AuthTokens) { stored = t }
    override fun clear() { stored = null }
}
