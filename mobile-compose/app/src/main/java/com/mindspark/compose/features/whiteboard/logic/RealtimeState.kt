package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.whiteboard.model.Participant
import com.mindspark.compose.features.whiteboard.model.RoomEvent

const val LOCK_TTL_MS = 3000L
const val CURSOR_IDLE_MS = 5000L

data class Lock(
    val objectType: String,
    val id: String,
    val userId: Long,
    val userName: String,
    val expiresAtMillis: Long,
    val isMoving: Boolean = false
)

data class RemoteCursor(
    val userId: Long,
    val name: String,
    val color: String,
    val x: Float,
    val y: Float,
    val lastSeenMillis: Long
)

data class LiveStroke(
    val strokeId: String,
    val userId: Long,
    val color: String,
    val width: Float,
    val opacity: Float,
    val points: List<List<Float>>
)

data class RealtimeState(
    val locks: Map<String, Lock> = emptyMap(), // "card:id" or "drawing:id"
    val cursors: Map<Long, RemoteCursor> = emptyMap(),
    val liveStrokes: Map<String, LiveStroke> = emptyMap(),
    val online: List<Participant> = emptyList()
)

fun reduce(
    s: RealtimeState,
    e: RoomEvent,
    nowMillis: Long,
    selfUserId: Long
): RealtimeState {
    return when (e) {
        is RoomEvent.ObjectLocked -> {
            // RF3: Own events do not create locks for self
            if (e.userId == selfUserId) return s
            val key = "${e.objectType}:${e.id}"
            val lock = Lock(
                objectType = e.objectType,
                id = e.id,
                userId = e.userId,
                userName = e.name,
                expiresAtMillis = nowMillis + LOCK_TTL_MS
            )
            s.copy(locks = s.locks + (key to lock))
        }

        is RoomEvent.ObjectUnlocked -> {
            val key = "${e.objectType}:${e.id}"
            s.copy(locks = s.locks - key)
        }

        is RoomEvent.CardMove -> {
            if (e.by != null && e.by == selfUserId) return s
            val key = "card:${e.id}"
            val existing = s.locks[key]
            if (existing != null) {
                s.copy(locks = s.locks + (key to existing.copy(isMoving = true, expiresAtMillis = nowMillis + LOCK_TTL_MS)))
            } else if (e.by != null) {
                // If no object-locked message was received or it expired, synthesize the lock using sender id
                val senderName = s.online.find { it.userId == e.by }?.name
                    ?: s.cursors[e.by]?.name
                    ?: "User #${e.by}"
                val lock = Lock(
                    objectType = "card",
                    id = e.id,
                    userId = e.by,
                    userName = senderName,
                    expiresAtMillis = nowMillis + LOCK_TTL_MS,
                    isMoving = true
                )
                s.copy(locks = s.locks + (key to lock))
            } else {
                s
            }
        }

        is RoomEvent.DrawingMove -> {
            if (e.by != null && e.by == selfUserId) return s
            val key = "drawing:${e.id}"
            val existing = s.locks[key]
            if (existing != null) {
                s.copy(locks = s.locks + (key to existing.copy(isMoving = true, expiresAtMillis = nowMillis + LOCK_TTL_MS)))
            } else if (e.by != null) {
                val senderName = s.online.find { it.userId == e.by }?.name
                    ?: s.cursors[e.by]?.name
                    ?: "User #${e.by}"
                val lock = Lock(
                    objectType = "drawing",
                    id = e.id,
                    userId = e.by,
                    userName = senderName,
                    expiresAtMillis = nowMillis + LOCK_TTL_MS,
                    isMoving = true
                )
                s.copy(locks = s.locks + (key to lock))
            } else {
                s
            }
        }

        is RoomEvent.CursorMove -> {
            // RF3: Own events do not create cursors for self
            if (e.userId == selfUserId) return s
            val cursor = RemoteCursor(
                userId = e.userId,
                name = e.name,
                color = e.color,
                x = e.x,
                y = e.y,
                lastSeenMillis = nowMillis
            )
            s.copy(cursors = s.cursors + (e.userId to cursor))
        }

        is RoomEvent.CursorLeave -> {
            s.copy(cursors = s.cursors - e.userId)
        }

        is RoomEvent.StrokePoints -> {
            // RF3: Own events do not create live strokes for self
            if (e.userId == selfUserId) return s
            val existing = s.liveStrokes[e.strokeId]
            val accumulatedPoints = if (existing != null) {
                existing.points + e.points
            } else {
                e.points
            }
            val liveStroke = LiveStroke(
                strokeId = e.strokeId,
                userId = e.userId,
                color = e.color,
                width = e.width,
                opacity = e.opacity,
                points = accumulatedPoints
            )
            s.copy(liveStrokes = s.liveStrokes + (e.strokeId to liveStroke))
        }

        is RoomEvent.DrawingCreated -> {
            // Clear live stroke when finalized drawing created with same id
            val id = e.drawing.id
            if (s.liveStrokes.containsKey(id)) {
                s.copy(liveStrokes = s.liveStrokes - id)
            } else {
                s
            }
        }

        is RoomEvent.Presence -> {
            s.copy(online = e.participants)
        }

        else -> s
    }
}

fun expire(s: RealtimeState, nowMillis: Long): RealtimeState {
    val unexpiredLocks = s.locks.filterValues { it.expiresAtMillis > nowMillis }
    val activeCursors = s.cursors.filterValues { nowMillis - it.lastSeenMillis < CURSOR_IDLE_MS }

    if (unexpiredLocks.size == s.locks.size && activeCursors.size == s.cursors.size) {
        return s
    }
    return s.copy(locks = unexpiredLocks, cursors = activeCursors)
}
