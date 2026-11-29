package com.mindspark.compose.features.media.logic

import kotlin.math.roundToInt

object CanvasImageMath {
    const val MAX_CANVAS_IMAGES = 15
    const val MAX_CANVAS_IMAGES_MESSAGE = "Maximum of 15 canvas images reached for this room."
    const val ERASE_OWN_ONLY_MESSAGE = "You can only erase your own images."

    private const val MIN_SIDE = 60
    private const val MAX_SIDE = 1200
    private const val DEFAULT_LONG_SIDE = 240
    private const val WORLD_WIDTH = 1000
    private const val WORLD_HEIGHT = 500

    fun initialImageSize(naturalW: Int, naturalH: Int): Pair<Int, Int> {
        if (naturalW <= 0 || naturalH <= 0) {
            return DEFAULT_LONG_SIDE to 180
        }
        val ratio = naturalW.toDouble() / naturalH.toDouble()
        val rawW: Int
        val rawH: Int
        if (ratio >= 1.0) {
            rawW = DEFAULT_LONG_SIDE
            rawH = (DEFAULT_LONG_SIDE / ratio).roundToInt()
        } else {
            rawH = DEFAULT_LONG_SIDE
            rawW = (DEFAULT_LONG_SIDE * ratio).roundToInt()
        }
        return rawW.coerceIn(MIN_SIDE, MAX_SIDE) to rawH.coerceIn(MIN_SIDE, MAX_SIDE)
    }

    fun clampImagePosition(x: Float, y: Float, w: Int, h: Int): Pair<Int, Int> {
        val maxX = (WORLD_WIDTH - w).coerceAtLeast(0)
        val maxY = (WORLD_HEIGHT - h).coerceAtLeast(0)
        val clampedX = x.roundToInt().coerceIn(0, maxX)
        val clampedY = y.roundToInt().coerceIn(0, maxY)
        return clampedX to clampedY
    }

    fun resizeImage(w0: Int, h0: Int, dx: Float, dy: Float): Pair<Int, Int> {
        val newW = (w0 + dx).roundToInt().coerceIn(MIN_SIDE, MAX_SIDE)
        val newH = (h0 + dy).roundToInt().coerceIn(MIN_SIDE, MAX_SIDE)
        return newW to newH
    }

    fun canEraseImage(isOwner: Boolean, uploaderId: Long?, myId: Long?): Boolean {
        if (isOwner) return true
        return myId != null && uploaderId != null && uploaderId == myId
    }
}
