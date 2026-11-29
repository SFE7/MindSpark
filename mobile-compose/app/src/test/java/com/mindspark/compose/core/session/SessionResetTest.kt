package com.mindspark.compose.core.session

import com.mindspark.compose.core.auth.AuthUiState
import com.mindspark.compose.core.network.UserDto
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionResetTest {

    @Test
    fun `reset invokes every cleanup hook once`() {
        var notifications = 0
        var billing = 0
        var pendingCheckout = 0
        var imageCache = 0

        val reset = SessionReset(
            resetNotifications = { notifications++ },
            resetBilling = { billing++ },
            clearPendingCheckout = { pendingCheckout++ },
            clearImageCache = { imageCache++ },
        )

        reset.run()

        assertEquals(1, notifications)
        assertEquals(1, billing)
        assertEquals(1, pendingCheckout)
        assertEquals(1, imageCache)
    }

    @Test
    fun `onAuthState fires once per transition to SignedOut and never on SignedIn or repeat`() {
        var notifications = 0
        var billing = 0
        var pendingCheckout = 0
        var imageCache = 0

        val reset = SessionReset(
            resetNotifications = { notifications++ },
            resetBilling = { billing++ },
            clearPendingCheckout = { pendingCheckout++ },
            clearImageCache = { imageCache++ },
        )

        reset.onAuthState(AuthUiState.Loading)
        reset.onAuthState(AuthUiState.SignedIn(UserDto(id = 1L, username = "alice")))
        assertEquals(0, notifications)
        assertEquals(0, billing)
        assertEquals(0, pendingCheckout)
        assertEquals(0, imageCache)

        // Transition to SignedOut (e.g. manual signOut or sessionExpired)
        reset.onAuthState(AuthUiState.SignedOut)
        // Recomposition / duplicate SignedOut emission
        reset.onAuthState(AuthUiState.SignedOut)
        assertEquals(1, notifications)
        assertEquals(1, billing)
        assertEquals(1, pendingCheckout)
        assertEquals(1, imageCache)

        // Sign in as another user, then sign out again
        reset.onAuthState(AuthUiState.SignedIn(UserDto(id = 2L, username = "bob")))
        assertEquals(1, notifications)
        reset.onAuthState(AuthUiState.SignedOut)
        assertEquals(2, notifications)
        assertEquals(2, billing)
        assertEquals(2, pendingCheckout)
        assertEquals(2, imageCache)
    }
}
