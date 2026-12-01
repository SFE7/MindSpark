package com.mindspark.compose.features.whiteboard.model

import com.mindspark.compose.features.whiteboard.logic.DEFAULT_DRAW_COLOR

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

@Serializable
data class Participant(
    val userId: Long,
    val name: String
)

sealed interface RoomEvent {
    data class AuthSuccess(val userId: Long, val name: String) : RoomEvent
    data class Presence(val participants: List<Participant>) : RoomEvent
    data object Ping : RoomEvent
    data class CursorMove(val userId: Long, val name: String, val color: String, val x: Float, val y: Float) : RoomEvent
    data class CursorLeave(val userId: Long) : RoomEvent
    data class CardMove(val id: String, val x: Float, val y: Float, val by: Long? = null) : RoomEvent
    data class DrawingMove(val id: String, val offsetX: Float, val offsetY: Float, val by: Long? = null) : RoomEvent
    data class StrokePoints(
        val strokeId: String,
        val userId: Long,
        val color: String,
        val width: Float,
        val opacity: Float,
        val points: List<List<Float>>
    ) : RoomEvent
    data class ObjectLocked(val objectType: String, val id: String, val userId: Long, val name: String) : RoomEvent
    data class ObjectUnlocked(val objectType: String, val id: String) : RoomEvent
    data class IdeaCreated(val version: Long? = null, val idea: Idea) : RoomEvent
    data class IdeaUpdated(val version: Long? = null, val idea: Idea) : RoomEvent
    data class IdeaDeleted(val version: Long? = null, val id: String) : RoomEvent
    data class DrawingCreated(val version: Long? = null, val drawing: DrawingDto) : RoomEvent
    data class DrawingUpdated(val version: Long? = null, val drawing: DrawingDto) : RoomEvent
    data class DrawingDeleted(val version: Long? = null, val id: String) : RoomEvent
    data class CommentCreated(val version: Long? = null, val ideaId: String, val comment: CommentItem) : RoomEvent
    data class CommentUpdated(val version: Long? = null, val ideaId: String, val comment: CommentItem) : RoomEvent
    data class CommentDeleted(val version: Long? = null, val ideaId: String, val commentId: String) : RoomEvent
    data class CategoryCreated(val version: Long? = null, val category: Category) : RoomEvent
    data class CategoryUpdated(val version: Long? = null, val category: Category) : RoomEvent
    data class CategoryDeleted(val version: Long? = null, val id: Long) : RoomEvent
    data class VotePoolUpdated(val poolId: String, val status: String) : RoomEvent
    data object MediaChanged : RoomEvent
    data class SocketClosed(val code: Int, val reason: String) : RoomEvent
}

private val jsonParser = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

fun parseRoomEvent(text: String): RoomEvent? {
    return try {
        val root = jsonParser.parseToJsonElement(text).jsonObject
        val type = root["type"]?.jsonPrimitive?.content ?: return null

        when (type) {
            "auth.success" -> {
                val userId = root["userId"]?.jsonPrimitive?.longOrNull ?: return null
                val name = root["name"]?.jsonPrimitive?.content ?: ""
                RoomEvent.AuthSuccess(userId, name)
            }
            "presence" -> {
                val array = root["participants"]?.jsonArray ?: return null
                val participants = array.map {
                    jsonParser.decodeFromJsonElement<Participant>(it)
                }
                RoomEvent.Presence(participants)
            }
            "ping" -> RoomEvent.Ping
            "cursor-move" -> {
                val userId = root["userId"]?.jsonPrimitive?.longOrNull ?: return null
                val name = root["name"]?.jsonPrimitive?.content ?: ""
                val color = root["color"]?.jsonPrimitive?.content ?: DEFAULT_DRAW_COLOR
                val x = root["x"]?.jsonPrimitive?.floatOrNull ?: 0f
                val y = root["y"]?.jsonPrimitive?.floatOrNull ?: 0f
                RoomEvent.CursorMove(userId, name, color, x, y)
            }
            "cursor-leave" -> {
                val userId = root["userId"]?.jsonPrimitive?.longOrNull ?: return null
                RoomEvent.CursorLeave(userId)
            }
            "card-move" -> {
                val id = root["id"]?.jsonPrimitive?.content ?: return null
                val x = root["x"]?.jsonPrimitive?.floatOrNull ?: 0f
                val y = root["y"]?.jsonPrimitive?.floatOrNull ?: 0f
                val by = root["by"]?.jsonPrimitive?.longOrNull
                RoomEvent.CardMove(id, x, y, by)
            }
            "drawing-move" -> {
                val id = root["id"]?.jsonPrimitive?.content ?: return null
                val offsetX = root["offsetX"]?.jsonPrimitive?.floatOrNull ?: 0f
                val offsetY = root["offsetY"]?.jsonPrimitive?.floatOrNull ?: 0f
                val by = root["by"]?.jsonPrimitive?.longOrNull
                RoomEvent.DrawingMove(id, offsetX, offsetY, by)
            }
            "stroke-points" -> {
                val strokeId = root["strokeId"]?.jsonPrimitive?.content ?: return null
                val userId = root["userId"]?.jsonPrimitive?.longOrNull ?: 0L
                val color = root["color"]?.jsonPrimitive?.content ?: DEFAULT_DRAW_COLOR
                val width = root["width"]?.jsonPrimitive?.floatOrNull ?: 5f
                val opacity = root["opacity"]?.jsonPrimitive?.floatOrNull ?: 1f
                val pointsArray = root["points"]?.jsonArray ?: return null
                val points = pointsArray.map { pt ->
                    pt.jsonArray.map { it.jsonPrimitive.floatOrNull ?: 0f }
                }
                RoomEvent.StrokePoints(strokeId, userId, color, width, opacity, points)
            }
            "object-locked" -> {
                val objectType = root["objectType"]?.jsonPrimitive?.content ?: ""
                val id = root["id"]?.jsonPrimitive?.content ?: ""
                val userId = root["userId"]?.jsonPrimitive?.longOrNull ?: 0L
                val name = root["name"]?.jsonPrimitive?.content ?: ""
                RoomEvent.ObjectLocked(objectType, id, userId, name)
            }
            "object-unlocked" -> {
                val objectType = root["objectType"]?.jsonPrimitive?.content ?: ""
                val id = root["id"]?.jsonPrimitive?.content ?: ""
                RoomEvent.ObjectUnlocked(objectType, id)
            }
            "idea-created" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val ideaObj = root["idea"] ?: return null
                val idea = jsonParser.decodeFromJsonElement<Idea>(ideaObj)
                RoomEvent.IdeaCreated(version, idea)
            }
            "idea-updated" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val ideaObj = root["idea"] ?: return null
                val idea = jsonParser.decodeFromJsonElement<Idea>(ideaObj)
                RoomEvent.IdeaUpdated(version, idea)
            }
            "idea-deleted" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val id = root["id"]?.jsonPrimitive?.content ?: return null
                RoomEvent.IdeaDeleted(version, id)
            }
            "drawing-created" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val drawingObj = root["drawing"] ?: return null
                val drawing = jsonParser.decodeFromJsonElement<DrawingDto>(drawingObj)
                RoomEvent.DrawingCreated(version, drawing)
            }
            "drawing-updated" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val drawingObj = root["drawing"] ?: return null
                val drawing = jsonParser.decodeFromJsonElement<DrawingDto>(drawingObj)
                RoomEvent.DrawingUpdated(version, drawing)
            }
            "drawing-deleted" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val id = root["id"]?.jsonPrimitive?.content ?: return null
                RoomEvent.DrawingDeleted(version, id)
            }
            "comment-created" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val ideaId = root["ideaId"]?.jsonPrimitive?.content ?: return null
                val commentObj = root["comment"] ?: return null
                val comment = jsonParser.decodeFromJsonElement<CommentItem>(commentObj)
                RoomEvent.CommentCreated(version, ideaId, comment)
            }
            "comment-updated" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val ideaId = root["ideaId"]?.jsonPrimitive?.content ?: return null
                val commentObj = root["comment"] ?: return null
                val comment = jsonParser.decodeFromJsonElement<CommentItem>(commentObj)
                RoomEvent.CommentUpdated(version, ideaId, comment)
            }
            "comment-deleted" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val ideaId = root["ideaId"]?.jsonPrimitive?.content ?: return null
                val commentId = root["commentId"]?.jsonPrimitive?.content ?: return null
                RoomEvent.CommentDeleted(version, ideaId, commentId)
            }
            "category-created" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val catObj = root["category"] ?: return null
                val category = jsonParser.decodeFromJsonElement<Category>(catObj)
                RoomEvent.CategoryCreated(version, category)
            }
            "category-updated" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val catObj = root["category"] ?: return null
                val category = jsonParser.decodeFromJsonElement<Category>(catObj)
                RoomEvent.CategoryUpdated(version, category)
            }
            "category-deleted" -> {
                val version = root["version"]?.jsonPrimitive?.longOrNull
                val id = root["id"]?.jsonPrimitive?.longOrNull ?: return null
                RoomEvent.CategoryDeleted(version, id)
            }
            "VOTE_POOL_UPDATED", "vote-pool-updated" -> {
                val poolId = root["poolId"]?.jsonPrimitive?.content ?: return null
                val status = root["status"]?.jsonPrimitive?.content ?: "OPEN"
                RoomEvent.VotePoolUpdated(poolId, status)
            }
            "IDEA_ATTACHMENT_ADDED", "idea-attachment-added",
            "IDEA_ATTACHMENT_REMOVED", "idea-attachment-removed",
            "CANVAS_IMAGE_ADDED", "canvas-image-added",
            "CANVAS_IMAGE_UPDATED", "canvas-image-updated",
            "CANVAS_IMAGE_DELETED", "canvas-image-deleted" -> RoomEvent.MediaChanged
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}
