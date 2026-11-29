package com.mindspark.compose.core.network

import retrofit2.HttpException
import java.io.IOException

fun isConnectionError(t: Throwable): Boolean = t is IOException

fun httpCode(t: Throwable): Int? = (t as? HttpException)?.code()

fun isRoomStateError(t: Throwable): Boolean {
    val status = httpCode(t) ?: return false
    if (status != 403 && status != 409) return false
    val code = apiErrorCode(t)
    return code == null || code == "ROOM_CLOSED"
}
