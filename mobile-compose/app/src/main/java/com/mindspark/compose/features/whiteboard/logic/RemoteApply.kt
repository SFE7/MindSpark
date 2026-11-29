package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.RoomEvent
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.toElement
import com.mindspark.compose.features.whiteboard.ui.CanvasUiState

fun applyRemote(
    c: CanvasUiState,
    e: RoomEvent,
    selfUserId: Long,
    tombstones: Tombstones,
    positionGuard: PositionGuard,
    nowMillis: Long = System.currentTimeMillis()
): CanvasUiState {
    return when (e) {
        is RoomEvent.CardMove -> {
            // Update x, y for the matching idea
            val updatedIdeas = c.ideas.map { idea ->
                if (idea.id == e.id) {
                    val pending = positionGuard.getPendingMove("idea:${idea.id}")
                    if (pending != null) {
                        idea.copy(x = pending.x, y = pending.y)
                    } else {
                        idea.copy(x = e.x.toDouble(), y = e.y.toDouble())
                    }
                } else {
                    idea
                }
            }
            c.copy(ideas = updatedIdeas)
        }

        is RoomEvent.DrawingMove -> {
            // Update offsetX, offsetY for the matching element
            val updatedElements = c.elements.map { element ->
                if (element.id == e.id) {
                    val pending = positionGuard.getPendingMove("drawing:${element.id}")
                    val ox = pending?.x?.toFloat() ?: e.offsetX
                    val oy = pending?.y?.toFloat() ?: e.offsetY
                    when (element) {
                        is StrokeElement -> element.copy(offsetX = ox, offsetY = oy)
                        is ShapeElement -> element.copy(offsetX = ox, offsetY = oy)
                        else -> element
                    }
                } else {
                    element
                }
            }
            c.copy(elements = updatedElements)
        }

        is RoomEvent.IdeaCreated -> {
            val idea = e.idea
            if (tombstones.isDeleted(idea.id, nowMillis)) return c
            // If already present, replace; else append
            val exists = c.ideas.any { it.id == idea.id }
            val list = if (exists) {
                c.ideas.map { if (it.id == idea.id) idea else it }
            } else {
                c.ideas + idea
            }
            c.copy(ideas = positionGuard.applyIdeas(list))
        }

        is RoomEvent.IdeaUpdated -> {
            val idea = e.idea
            if (tombstones.isDeleted(idea.id, nowMillis)) return c
            if (c.ideas.none { it.id == idea.id }) return c
            val list = c.ideas.map { if (it.id == idea.id) idea else it }
            c.copy(ideas = positionGuard.applyIdeas(list))
        }

        is RoomEvent.IdeaDeleted -> {
            tombstones.mark(e.id, nowMillis)
            if (c.ideas.none { it.id == e.id }) return c
            c.copy(ideas = c.ideas.filterNot { it.id == e.id })
        }

        is RoomEvent.DrawingCreated -> {
            val dto = e.drawing
            if (tombstones.isDeleted(dto.id, nowMillis)) return c
            val element = dto.toElement()
            val exists = c.elements.any { it.id == element.id }
            val list = if (exists) {
                c.elements.map { if (it.id == element.id) element else it }
            } else {
                c.elements + element
            }
            c.copy(elements = positionGuard.applyDrawings(list))
        }

        is RoomEvent.DrawingUpdated -> {
            val dto = e.drawing
            if (tombstones.isDeleted(dto.id, nowMillis)) return c
            if (c.elements.none { it.id == dto.id }) return c
            val element = dto.toElement()
            val list = c.elements.map { if (it.id == element.id) element else it }
            c.copy(elements = positionGuard.applyDrawings(list))
        }

        is RoomEvent.DrawingDeleted -> {
            tombstones.mark(e.id, nowMillis)
            if (c.elements.none { it.id == e.id }) return c
            c.copy(elements = c.elements.filterNot { it.id == e.id })
        }

        is RoomEvent.CategoryCreated -> {
            val cat = e.category
            val exists = c.categories.any { it.id == cat.id }
            val list = if (exists) {
                c.categories.map { if (it.id == cat.id) cat else it }
            } else {
                c.categories + cat
            }
            c.copy(categories = list)
        }

        is RoomEvent.CategoryUpdated -> {
            val cat = e.category
            if (c.categories.none { it.id == cat.id }) return c
            val list = c.categories.map { if (it.id == cat.id) cat else it }
            c.copy(categories = list)
        }

        is RoomEvent.CategoryDeleted -> {
            if (c.categories.none { it.id == e.id }) return c
            c.copy(categories = c.categories.filterNot { it.id == e.id })
        }

        else -> c
    }
}
