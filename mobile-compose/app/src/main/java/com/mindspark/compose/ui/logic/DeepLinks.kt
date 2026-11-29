package com.mindspark.compose.ui.logic

fun routeForActionUrl(url: String?): String? {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    if (trimmed == "/billing") return "billing"
    if (trimmed.startsWith("/room/")) {
        val id = trimmed.removePrefix("/room/").trim()
        return if (id.isNotEmpty()) "room/$id" else null
    }
    if (trimmed.startsWith("/sessions/")) {
        val id = trimmed.removePrefix("/sessions/").trim()
        return if (id.isNotEmpty()) "sessions/$id" else null
    }
    return null
}
