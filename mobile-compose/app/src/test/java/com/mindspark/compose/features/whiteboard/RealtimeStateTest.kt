package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.CURSOR_IDLE_MS
import com.mindspark.compose.features.whiteboard.logic.LOCK_TTL_MS
import com.mindspark.compose.features.whiteboard.logic.LiveStroke
import com.mindspark.compose.features.whiteboard.logic.Lock
import com.mindspark.compose.features.whiteboard.logic.RealtimeState
import com.mindspark.compose.features.whiteboard.logic.RemoteCursor
import com.mindspark.compose.features.whiteboard.logic.expire
import com.mindspark.compose.features.whiteboard.logic.reduce
import com.mindspark.compose.features.whiteboard.model.Participant
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealtimeStateTest {

    @Test
    fun lockEventSetsExpiryAndExpireRemovesItAfterThreeSeconds() {
        val s0 = RealtimeState()
        val now = 10000L
        val event = RoomEvent.ObjectLocked(
            objectType = "card",
            id = "c1",
            userId = 2L,
            name = "Sarah"
        )

        val s1 = reduce(s0, event, nowMillis = now, selfUserId = 1L)
        val lock = s1.locks["card:c1"]
        assertNotNull(lock)
        assertEquals(now + LOCK_TTL_MS, lock?.expiresAtMillis)

        // After 2.9 seconds, still locked
        val s2 = expire(s1, nowMillis = now + 2900L)
        assertNotNull(s2.locks["card:c1"])

        // After 3.0 seconds, lock is removed
        val s3 = expire(s1, nowMillis = now + 3000L)
        assertNull(s3.locks["card:c1"])
    }

    @Test
    fun objectUnlockedRemovesLockImmediately() {
        val s0 = RealtimeState(
            locks = mapOf("card:c1" to Lock("card", "c1", 2L, "Sarah", 50000L))
        )
        val event = RoomEvent.ObjectUnlocked(objectType = "card", id = "c1")
        val s1 = reduce(s0, event, nowMillis = 1000L, selfUserId = 1L)
        assertNull(s1.locks["card:c1"])
    }

    @Test
    fun cardMoveAndDrawingMoveMarkLockAsMoving() {
        val s0 = RealtimeState(
            locks = mapOf(
                "card:c1" to Lock("card", "c1", 2L, "Sarah", 50000L),
                "drawing:d1" to Lock("drawing", "d1", 3L, "Alex", 50000L)
            )
        )
        val s1 = reduce(s0, RoomEvent.CardMove("c1", 100f, 200f), nowMillis = 1000L, selfUserId = 1L)
        assertTrue(s1.locks["card:c1"]?.isMoving == true)
        assertEquals("Sarah", s1.locks["card:c1"]?.userName)

        val s2 = reduce(s1, RoomEvent.DrawingMove("d1", 10f, 20f), nowMillis = 1000L, selfUserId = 1L)
        assertTrue(s2.locks["drawing:d1"]?.isMoving == true)
        assertEquals("Alex", s2.locks["drawing:d1"]?.userName)

        // Synthesize lock from CardMove with 'by' even if ObjectLocked was missed
        val s3 = reduce(RealtimeState(online = listOf(Participant(4L, "John"))), RoomEvent.CardMove("c2", 50f, 50f, by = 4L), nowMillis = 2000L, selfUserId = 1L)
        assertTrue(s3.locks["card:c2"]?.isMoving == true)
        assertEquals("John", s3.locks["card:c2"]?.userName)
    }

    @Test
    fun cursorRemovedAfterIdle_cursorLeaveRemovesImmediately() {
        val s0 = RealtimeState()
        val now = 10000L
        val move = RoomEvent.CursorMove(userId = 2L, name = "Sarah", color = "#ff0000", x = 100f, y = 150f)
        val s1 = reduce(s0, move, nowMillis = now, selfUserId = 1L)

        assertNotNull(s1.cursors[2L])
        assertEquals(100f, s1.cursors[2L]?.x)

        // Expire after 4900ms: still there
        val s2 = expire(s1, nowMillis = now + 4900L)
        assertNotNull(s2.cursors[2L])

        // Expire after 5000ms: removed due to idle
        val s3 = expire(s1, nowMillis = now + CURSOR_IDLE_MS)
        assertNull(s3.cursors[2L])

        // Cursor leave removes immediately
        val leave = RoomEvent.CursorLeave(userId = 2L)
        val s4 = reduce(s1, leave, nowMillis = now + 100L, selfUserId = 1L)
        assertNull(s4.cursors[2L])
    }

    @Test
    fun strokePointsAccumulateByStrokeId_andClearWhenDrawingCreatedWithSameId() {
        val s0 = RealtimeState()
        val e1 = RoomEvent.StrokePoints(
            strokeId = "str-1",
            userId = 2L,
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            points = listOf(listOf(10f, 10f), listOf(20f, 20f))
        )
        val s1 = reduce(s0, e1, nowMillis = 1000L, selfUserId = 1L)
        val live1 = s1.liveStrokes["str-1"]
        assertNotNull(live1)
        assertEquals(2, live1?.points?.size)

        // Next batch of points for same stroke accumulates
        val e2 = RoomEvent.StrokePoints(
            strokeId = "str-1",
            userId = 2L,
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            points = listOf(listOf(30f, 30f))
        )
        val s2 = reduce(s1, e2, nowMillis = 1050L, selfUserId = 1L)
        val live2 = s2.liveStrokes["str-1"]
        assertEquals(3, live2?.points?.size)

        // When drawing is created with same id, live stroke is cleared
        val e3 = RoomEvent.DrawingCreated(
            version = 1L,
            drawing = com.mindspark.compose.features.whiteboard.model.DrawingDto(id = "str-1")
        )
        val s3 = reduce(s2, e3, nowMillis = 1100L, selfUserId = 1L)
        assertNull(s3.liveStrokes["str-1"])
    }

    @Test
    fun rf3_ownEventsDoNotCreateLocksOrCursorsForSelf() {
        val s0 = RealtimeState()
        val selfId = 1L

        val ownLock = RoomEvent.ObjectLocked("card", "c1", userId = selfId, name = "Self")
        val s1 = reduce(s0, ownLock, nowMillis = 1000L, selfUserId = selfId)
        assertTrue(s1.locks.isEmpty())

        val ownCursor = RoomEvent.CursorMove(userId = selfId, name = "Self", color = "#000", x = 1f, y = 2f)
        val s2 = reduce(s1, ownCursor, nowMillis = 1000L, selfUserId = selfId)
        assertTrue(s2.cursors.isEmpty())

        val ownStroke = RoomEvent.StrokePoints("str-1", userId = selfId, color = "#000", width = 5f, opacity = 1f, points = listOf(listOf(1f, 1f)))
        val s3 = reduce(s2, ownStroke, nowMillis = 1000L, selfUserId = selfId)
        assertTrue(s3.liveStrokes.isEmpty())
    }

    @Test
    fun presenceEventReplacesOnlineList() {
        val s0 = RealtimeState(online = listOf(Participant(userId = 5L, name = "Old")))
        val newParticipants = listOf(Participant(1L, "Alice"), Participant(2L, "Bob"))
        val event = RoomEvent.Presence(participants = newParticipants)

        val s1 = reduce(s0, event, nowMillis = 1000L, selfUserId = 1L)
        assertEquals(newParticipants, s1.online)
    }
}
