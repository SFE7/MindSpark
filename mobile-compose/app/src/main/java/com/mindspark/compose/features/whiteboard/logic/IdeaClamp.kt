package com.mindspark.compose.features.whiteboard.logic

import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt

fun clampIdeaPosition(x: Float, y: Float): Pair<Int, Int> {
    val clampedX = x.roundToInt().coerceIn(30, 970)
    val clampedY = y.roundToInt().coerceIn(20, 480)
    return Pair(clampedX, clampedY)
}

fun screenDeltaToWorld(delta: Offset, vp: ViewportState, density: Float): Offset {
    val effectiveScale = vp.scale * density
    return Offset(delta.x / effectiveScale, delta.y / effectiveScale)
}

fun localDeltaToWorld(delta: Offset, density: Float): Offset {
    return Offset(delta.x / density, delta.y / density)
}
