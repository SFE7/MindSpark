package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.PositionGuard
import com.mindspark.compose.features.whiteboard.logic.Tombstones
import com.mindspark.compose.features.whiteboard.logic.applyRemote
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.ui.CanvasUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteApplyTest {

    @Test
    fun rf3_sameDrawingCreatedTwiceYieldsOneElement() {
        val state = CanvasUiState()
        val tombstones = Tombstones()
        val positionGuard = PositionGuard()

        val drawingDto = DrawingDto(
            id = "d1",
            kind = "pen",
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            payload = "[{\"x\":10.0,\"y\":20.0}]"
        )
        val drawingCreated = RoomEvent.DrawingCreated(version = 1L, drawing = drawingDto)

        val once = applyRemote(state, drawingCreated, selfUserId = 1L, tombstones, positionGuard)
        val twice = applyRemote(once, drawingCreated, selfUserId = 1L, tombstones, positionGuard)

        assertEquals(1, once.elements.size)
        assertEquals(once.elements.size, twice.elements.size)
    }

    @Test
    fun rf3_deleteOrUpdateForUnknownIdLeavesStateUnchanged() {
        val stroke = StrokeElement(
            id = "d1",
            authorId = 1L,
            tool = "pen",
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            points = emptyList(),
            offsetX = 0f,
            offsetY = 0f
        )
        val state = CanvasUiState(
            ideas = listOf(Idea(id = "i1", title = "Idea 1")),
            elements = listOf(stroke),
            categories = listOf(Category(id = 1L, title = "Cat 1"))
        )
        val tombstones = Tombstones()
        val positionGuard = PositionGuard()

        val deleteUnknownIdea = RoomEvent.IdeaDeleted(version = 1L, id = "unknown")
        val s1 = applyRemote(state, deleteUnknownIdea, 1L, tombstones, positionGuard)
        assertEquals(state, s1)

        val deleteUnknownDrawing = RoomEvent.DrawingDeleted(version = 1L, id = "unknown")
        val s2 = applyRemote(state, deleteUnknownDrawing, 1L, tombstones, positionGuard)
        assertEquals(state, s2)

        val deleteUnknownCategory = RoomEvent.CategoryDeleted(version = 1L, id = 999L)
        val s3 = applyRemote(state, deleteUnknownCategory, 1L, tombstones, positionGuard)
        assertEquals(state, s3)
    }

    @Test
    fun deletedIdIsNotRevivedBySyncWithin60Seconds() {
        val state = CanvasUiState()
        val tombstones = Tombstones()
        val positionGuard = PositionGuard()
        val now = 10000L

        // Delete an idea to mark tombstone
        tombstones.mark("i1", now)

        val idea = Idea(id = "i1", title = "Revived Idea")
        val ideaCreated = RoomEvent.IdeaCreated(version = 1L, idea = idea)

        // Remote creation event arrives within 60s
        val result = applyRemote(state, ideaCreated, 1L, tombstones, positionGuard, nowMillis = now + 1000L)
        assertTrue(result.ideas.none { it.id == "i1" })

        // After 60 seconds (60001ms), tombstone has expired
        val afterExpiry = applyRemote(state, ideaCreated, 1L, tombstones, positionGuard, nowMillis = now + 60001L)
        assertTrue(afterExpiry.ideas.any { it.id == "i1" })
    }

    @Test
    fun rf7_undoThenImmediateRedoOfSameIdIsNotBlockedByTombstone() {
        val state = CanvasUiState()
        val tombstones = Tombstones()
        val positionGuard = PositionGuard()
        val now = 10000L

        tombstones.mark("d1", now)
        assertTrue(tombstones.isDeleted("d1", now))

        // Redo unmarks the tombstone
        tombstones.unmark("d1")
        assertFalse(tombstones.isDeleted("d1", now))

        val drawingDto = DrawingDto(id = "d1", kind = "pen", payload = "[]")
        val drawingCreated = RoomEvent.DrawingCreated(version = 2L, drawing = drawingDto)
        val result = applyRemote(state, drawingCreated, 1L, tombstones, positionGuard, nowMillis = now)
        assertEquals(1, result.elements.size)
    }

    @Test
    fun remoteCardMoveChangesOnlyThatIdea_andRespectsPendingLocalMove() {
        val idea1 = Idea(id = "i1", title = "Idea 1", x = 100.0, y = 100.0)
        val idea2 = Idea(id = "i2", title = "Idea 2", x = 200.0, y = 200.0)
        val state = CanvasUiState(ideas = listOf(idea1, idea2))
        val tombstones = Tombstones()
        val positionGuard = PositionGuard()

        // 1. Move idea2 remotely from someone else
        val moveEvent = RoomEvent.CardMove(id = "i2", x = 250f, y = 260f, by = 2L)
        val s1 = applyRemote(state, moveEvent, selfUserId = 1L, tombstones, positionGuard)

        val updatedIdea1 = s1.ideas.find { it.id == "i1" }
        val updatedIdea2 = s1.ideas.find { it.id == "i2" }
        assertEquals(100.0, updatedIdea1?.x ?: 0.0, 0.01)
        assertEquals(250.0, updatedIdea2?.x ?: 0.0, 0.01)
        assertEquals(260.0, updatedIdea2?.y ?: 0.0, 0.01)

        // 2. PositionGuard has a pending local move for i1
        positionGuard.registerDrop("idea:i1", 120.0, 130.0)

        // Incoming remote move for i1 should be guarded if pending
        val moveEventForI1 = RoomEvent.CardMove(id = "i1", x = 999f, y = 999f, by = 2L)
        val s2 = applyRemote(s1, moveEventForI1, selfUserId = 1L, tombstones, positionGuard)
        val guardedIdea1 = s2.ideas.find { it.id == "i1" }
        assertEquals(120.0, guardedIdea1?.x ?: 0.0, 0.01)
        assertEquals(130.0, guardedIdea1?.y ?: 0.0, 0.01)
    }
}
