package com.mindspark.compose.core.session

import com.mindspark.compose.core.auth.AuthUiState

class SessionReset(
    private val resetNotifications: () -> Unit,
    private val resetBilling: () -> Unit,
    private val clearPendingCheckout: () -> Unit,
    private val clearImageCache: () -> Unit,
    private val clearWhiteboardPrefs: () -> Unit = {},
) {
    private var wasSignedOut = false

    fun run() {
        resetNotifications()
        resetBilling()
        clearPendingCheckout()
        clearImageCache()
        clearWhiteboardPrefs()
    }

    fun onAuthState(state: AuthUiState) {
        when (state) {
            is AuthUiState.SignedOut -> {
                if (!wasSignedOut) {
                    wasSignedOut = true
                    run()
                }
            }
            is AuthUiState.SignedIn -> {
                wasSignedOut = false
            }
            else -> Unit
        }
    }
}
