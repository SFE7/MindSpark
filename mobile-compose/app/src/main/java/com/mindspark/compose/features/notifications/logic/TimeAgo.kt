package com.mindspark.compose.features.notifications.logic

import java.time.Instant

fun timeAgo(createdAtIso: String, nowMillis: Long = System.currentTimeMillis()): String {
    if (createdAtIso.isBlank()) return ""
    val createdMillis = try {
        Instant.parse(createdAtIso).toEpochMilli()
    } catch (_: Exception) {
        return ""
    }
    val diffSeconds = ((nowMillis - createdMillis) / 1000L).coerceAtLeast(0L)
    if (diffSeconds < 60L) return "just now"
    val minutes = diffSeconds / 60L
    if (minutes < 60L) return "${minutes}m ago"
    val hours = minutes / 60L
    if (hours < 24L) return "${hours}h ago"
    val days = hours / 24L
    return "${days}d ago"
}

fun routeForActionUrl(actionUrl: String?): String? {
    val trimmed = actionUrl?.trim()?.removePrefix("/") ?: return null
    return trimmed.ifEmpty { null }
}
