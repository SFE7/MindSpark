package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.whiteboard.model.WorldPoint
import kotlin.math.hypot

/**
 * Simplifies a sequence of points using radial distance threshold.
 * Same algorithm as web drawing-hit-test.ts simplifyPoints.
 */
fun simplifyPoints(points: List<WorldPoint>, tolerance: Float = 1.5f): List<WorldPoint> {
    if (points.size <= 2) return points
    val result = ArrayList<WorldPoint>(points.size)
    result.add(points[0])
    var prev = points[0]

    for (i in 1 until points.size - 1) {
        val pt = points[i]
        if (hypot(pt.x - prev.x, pt.y - prev.y) >= tolerance) {
            result.add(pt)
            prev = pt
        }
    }

    result.add(points.last())
    return result
}
