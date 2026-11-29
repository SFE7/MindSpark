package com.mindspark.compose.ui

object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val ROOM = "room/{roomId}"
    const val SESSIONS = "sessions"
    const val SESSION_DETAIL = "sessions/{id}"
    const val BILLING = "billing"

    fun room(roomId: String) = "room/$roomId"
    fun sessionDetail(id: String) = "sessions/$id"
}
