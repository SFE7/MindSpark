package com.mindspark.compose.core.auth

import java.io.IOException

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val idToken: String,
    val expiresAtMillis: Long
)

class SessionExpired : Exception("Session expired")

class AuthRejectedException(message: String) : Exception(message)

class TransientAuthException(message: String) : IOException(message)
