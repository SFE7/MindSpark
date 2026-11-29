package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import kotlin.math.abs

enum class MoveStatus { SAVING, SAVED }

data class PendingMove(
    val seq: Int,
    var x: Double,
    var y: Double,
    var status: MoveStatus,
    var clearAfterPollGen: Int,
    var timestamp: Long = System.currentTimeMillis()
)

class PositionGuard {
    private val pendingMoves = mutableMapOf<String, PendingMove>()
    private val confirmedPositions = mutableMapOf<String, Pair<Double, Double>>()
    private var moveSequence = 0
    private var pollGeneration = 0
    private val safetyNetMs = 5000L

    fun nextPollGeneration(): Int {
        return ++pollGeneration
    }

    fun getPollGeneration(): Int = pollGeneration

    fun registerDrop(key: String, x: Double, y: Double): Int {
        val seq = ++moveSequence
        pendingMoves[key] = PendingMove(
            seq = seq,
            x = x,
            y = y,
            status = MoveStatus.SAVING,
            clearAfterPollGen = Int.MAX_VALUE
        )
        return seq
    }

    fun trackConfirmedPosition(key: String, x: Double, y: Double) {
        confirmedPositions[key] = Pair(x, y)
    }

    fun getConfirmedPosition(key: String): Pair<Double, Double>? = confirmedPositions[key]

    fun getPendingMove(key: String): PendingMove? = pendingMoves[key]

    fun onSaveSuccess(key: String, seq: Int, updatedX: Double? = null, updatedY: Double? = null): Boolean {
        val pending = pendingMoves[key] ?: return false
        if (pending.seq != seq) return false

        val x = updatedX ?: pending.x
        val y = updatedY ?: pending.y
        confirmedPositions[key] = Pair(x, y)

        pending.status = MoveStatus.SAVED
        pending.x = x
        pending.y = y
        pending.clearAfterPollGen = pollGeneration + 1
        pending.timestamp = System.currentTimeMillis()
        return true
    }

    fun onSaveFailure(key: String, seq: Int): Pair<Double, Double>? {
        val pending = pendingMoves[key] ?: return null
        if (pending.seq != seq) return null

        pendingMoves.remove(key)
        return confirmedPositions[key]
    }

    fun onPollReceived(pollGen: Int) {
        val now = System.currentTimeMillis()
        val toRemove = mutableListOf<String>()

        for ((key, pending) in pendingMoves) {
            if (pending.status == MoveStatus.SAVED) {
                if (pollGen >= pending.clearAfterPollGen || (now - pending.timestamp >= safetyNetMs)) {
                    toRemove.add(key)
                }
            }
        }
        toRemove.forEach { pendingMoves.remove(it) }
    }

    fun applyIdeas(ideas: List<Idea>): List<Idea> {
        return ideas.map { idea ->
            val pending = pendingMoves["idea:${idea.id}"]
            if (pending != null) {
                idea.copy(x = pending.x, y = pending.y)
            } else {
                idea
            }
        }
    }

    fun applyImages(images: List<com.mindspark.compose.features.media.model.CanvasImage>): List<com.mindspark.compose.features.media.model.CanvasImage> {
        return images.map { img ->
            val pending = pendingMoves["image:${img.id}"]
            if (pending != null) {
                img.copy(x = pending.x, y = pending.y)
            } else {
                img
            }
        }
    }

    fun applyDrawings(elements: List<DrawingElement>): List<DrawingElement> {
        return elements.map { el ->
            val pending = pendingMoves["drawing:${el.id}"]
            if (pending != null) {
                when (el) {
                    is StrokeElement -> el.copy(offsetX = pending.x.toFloat(), offsetY = pending.y.toFloat())
                    is ShapeElement -> el.copy(offsetX = pending.x.toFloat(), offsetY = pending.y.toFloat())
                    else -> el
                }
            } else {
                el
            }
        }
    }

    fun clear() {
        pendingMoves.clear()
        confirmedPositions.clear()
        moveSequence = 0
        pollGeneration = 0
    }
}
