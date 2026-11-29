package com.mindspark.compose.features.whiteboard.logic

class Tombstones {
    private val tombstones = mutableMapOf<String, Long>()

    fun mark(id: String, nowMillis: Long) {
        tombstones[id] = nowMillis
    }

    fun unmark(id: String) {
        tombstones.remove(id)
    }

    fun isDeleted(id: String, nowMillis: Long): Boolean {
        val markedAt = tombstones[id] ?: return false
        if (nowMillis - markedAt < 60000L) {
            return true
        }
        tombstones.remove(id)
        return false
    }
}
