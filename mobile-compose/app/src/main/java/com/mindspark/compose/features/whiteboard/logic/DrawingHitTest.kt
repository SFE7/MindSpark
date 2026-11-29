package com.mindspark.compose.features.whiteboard.logic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.UnknownElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Converts screen pixel tolerance (default 6px) to world units (0..1000).
 * toleranceInWorldUnits = (screenPx / density) / viewport.scale
 */
fun toleranceInWorldUnits(screenPx: Float = 6f, vp: ViewportState, density: Float): Float {
    if (density <= 0f || vp.scale <= 0f) return 6f
    return (screenPx / density) / vp.scale
}

/**
 * Shortest distance from point p to line segment vw.
 */
fun distToSegment(p: Offset, v: Offset, w: Offset): Float {
    val l2 = (v.x - w.x) * (v.x - w.x) + (v.y - w.y) * (v.y - w.y)
    if (l2 == 0f) return hypot(p.x - v.x, p.y - v.y)
    var t = ((p.x - v.x) * (w.x - v.x) + (p.y - v.y) * (w.y - v.y)) / l2
    t = max(0f, min(1f, t))
    return hypot(p.x - (v.x + t * (w.x - v.x)), p.y - (v.y + t * (w.y - v.y)))
}

/**
 * Tests if point p hits a freehand stroke.
 * effective tolerance = max(tol, width / 2 + tol); one point = distance to that point; offsets applied.
 */
fun hitTestStroke(p: Offset, stroke: StrokeElement, tolerance: Float): Boolean {
    val points = stroke.points
    if (points.isEmpty()) return false
    val effectiveTolerance = max(tolerance, stroke.width / 2f + tolerance)
    val ox = stroke.offsetX
    val oy = stroke.offsetY

    if (points.size == 1) {
        val pt = Offset(points[0].x + ox, points[0].y + oy)
        return hypot(p.x - pt.x, p.y - pt.y) <= effectiveTolerance
    }

    for (i in 0 until points.size - 1) {
        val p1 = Offset(points[i].x + ox, points[i].y + oy)
        val p2 = Offset(points[i + 1].x + ox, points[i + 1].y + oy)
        if (distToSegment(p, p1, p2) <= effectiveTolerance) {
            return true
        }
    }
    return false
}

/**
 * Tests if point p hits a shape.
 * Circle: normalised ellipse with +tolerance.
 * Triangle: barycentric test, else distance to its three edges.
 * Rectangle: bounding box +tolerance.
 * Offsets applied.
 */
fun hitTestShape(p: Offset, shape: ShapeElement, tolerance: Float): Boolean {
    val ox = shape.offsetX
    val oy = shape.offsetY
    val x = shape.x + ox
    val y = shape.y + oy
    val w = shape.width
    val h = shape.height

    if (shape.kind == "circle") {
        val cx = x + w / 2f
        val cy = y + h / 2f
        val rx = w / 2f + tolerance
        val ry = h / 2f + tolerance
        if (rx <= 0f || ry <= 0f) return false
        val normalized = ((p.x - cx) / rx) * ((p.x - cx) / rx) + ((p.y - cy) / ry) * ((p.y - cy) / ry)
        return normalized <= 1f
    }

    if (shape.kind == "triangle") {
        val v1 = Offset(x + w / 2f, y)
        val v2 = Offset(x + w, y + h)
        val v3 = Offset(x, y + h)

        fun sign(p1: Offset, p2: Offset, p3: Offset): Float {
            return (p1.x - p3.x) * (p2.y - p3.y) - (p2.x - p3.x) * (p1.y - p3.y)
        }

        val d1 = sign(p, v1, v2)
        val d2 = sign(p, v2, v3)
        val d3 = sign(p, v3, v1)

        val hasNeg = (d1 < 0f) || (d2 < 0f) || (d3 < 0f)
        val hasPos = (d1 > 0f) || (d2 > 0f) || (d3 > 0f)

        if (!(hasNeg && hasPos)) return true

        return (
            distToSegment(p, v1, v2) <= tolerance ||
            distToSegment(p, v2, v3) <= tolerance ||
            distToSegment(p, v3, v1) <= tolerance
        )
    }

    // Rectangle default
    return (
        p.x >= x - tolerance &&
        p.x <= x + w + tolerance &&
        p.y >= y - tolerance &&
        p.y <= y + h + tolerance
    )
}

/**
 * Returns the top-most (last drawn) element that hits the point, or null.
 * UnknownElement never hits.
 */
fun topHit(elements: List<DrawingElement>, p: Offset, tolerance: Float): DrawingElement? {
    for (i in elements.indices.reversed()) {
        val elem = elements[i]
        when (elem) {
            is StrokeElement -> if (hitTestStroke(p, elem, tolerance)) return elem
            is ShapeElement -> if (hitTestShape(p, elem, tolerance)) return elem
            is UnknownElement -> Unit
        }
    }
    return null
}

/**
 * Computes bounding box for a drawing element with offsets applied.
 */
fun boundingBox(e: DrawingElement): Rect {
    return when (e) {
        is StrokeElement -> {
            if (e.points.isEmpty()) {
                Rect(e.offsetX, e.offsetY, e.offsetX, e.offsetY)
            } else {
                var minX = Float.POSITIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var maxY = Float.NEGATIVE_INFINITY

                for (pt in e.points) {
                    val px = pt.x + e.offsetX
                    val py = pt.y + e.offsetY
                    if (px < minX) minX = px
                    if (py < minY) minY = py
                    if (px > maxX) maxX = px
                    if (py > maxY) maxY = py
                }
                Rect(minX, minY, maxX, maxY)
            }
        }
        is ShapeElement -> {
            val left = e.x + e.offsetX
            val top = e.y + e.offsetY
            Rect(left, top, left + e.width, top + e.height)
        }
        is UnknownElement -> Rect.Zero
    }
}
