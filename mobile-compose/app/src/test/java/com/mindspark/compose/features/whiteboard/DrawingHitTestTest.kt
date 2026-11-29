package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.mindspark.compose.features.whiteboard.logic.ViewportState
import com.mindspark.compose.features.whiteboard.logic.boundingBox
import com.mindspark.compose.features.whiteboard.logic.distToSegment
import com.mindspark.compose.features.whiteboard.logic.hitTestShape
import com.mindspark.compose.features.whiteboard.logic.hitTestStroke
import com.mindspark.compose.features.whiteboard.logic.simplifyPoints
import com.mindspark.compose.features.whiteboard.logic.toleranceInWorldUnits
import com.mindspark.compose.features.whiteboard.logic.topHit
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.UnknownElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingHitTestTest {

    private fun stroke(
        width: Float = 5f,
        points: List<WorldPoint>,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ) = StrokeElement(
        id = "s1",
        authorId = 1L,
        tool = "pen",
        color = "#273b3b",
        width = width,
        opacity = 1f,
        points = points,
        offsetX = offsetX,
        offsetY = offsetY
    )

    private fun shape(
        kind: String,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ) = ShapeElement(
        id = "sh1",
        authorId = 1L,
        kind = kind,
        color = "#273b3b",
        x = x,
        y = y,
        width = width,
        height = height,
        offsetX = offsetX,
        offsetY = offsetY,
        strokeWidth = 2f,
        opacity = 1f
    )

    @Test
    fun toleranceInWorldUnitsMatchesViewportScaleAndDensity() {
        val vp = ViewportState(scale = 2.0f)
        val density = 3.0f
        // screenPx = 6px -> in dp = 6 / 3 = 2dp -> in world units = 2dp / scale = 2 / 2.0 = 1.0f
        assertEquals(1.0f, toleranceInWorldUnits(6f, vp, density), 0.001f)
    }

    @Test
    fun strokeSegmentHitWithinToleranceMissOutside() {
        val s = stroke(width = 5f, points = listOf(WorldPoint(0f, 0f), WorldPoint(100f, 0f)))
        // effective tolerance = max(6, 2.5 + 6) = 8.5
        assertTrue(hitTestStroke(Offset(50f, 5f), s, tolerance = 6f))
        assertFalse(hitTestStroke(Offset(50f, 40f), s, tolerance = 6f))
    }

    @Test
    fun onePointStrokeHitsByDistance() {
        val s = stroke(width = 5f, points = listOf(WorldPoint(50f, 50f)))
        assertTrue(hitTestStroke(Offset(52f, 50f), s, tolerance = 6f))
        assertFalse(hitTestStroke(Offset(70f, 70f), s, tolerance = 6f))
    }

    @Test
    fun rectangleInsideAndNearEdgeHit_farMisses() {
        val rect = shape("rectangle", 100f, 100f, 50f, 40f)
        assertTrue(hitTestShape(Offset(120f, 120f), rect, tolerance = 5f))
        assertTrue(hitTestShape(Offset(153f, 120f), rect, tolerance = 5f)) // within tolerance
        assertFalse(hitTestShape(Offset(200f, 200f), rect, tolerance = 5f))
    }

    @Test
    fun circleUsesEllipseWithTolerance() {
        val circle = shape("circle", 100f, 100f, 50f, 50f)
        assertTrue(hitTestShape(Offset(125f, 125f), circle, tolerance = 5f))
        assertFalse(hitTestShape(Offset(100f, 100f), circle, tolerance = 5f)) // corner outside
    }

    @Test
    fun triangleInsideHits_outsideAwayFromEdgesMisses() {
        val triangle = shape("triangle", 100f, 100f, 60f, 60f)
        assertTrue(hitTestShape(Offset(130f, 140f), triangle, tolerance = 5f))
        assertFalse(hitTestShape(Offset(102f, 102f), triangle, tolerance = 2f))
    }

    @Test
    fun topHitReturnsLastElement() {
        val s1 = stroke(width = 5f, points = listOf(WorldPoint(0f, 0f), WorldPoint(100f, 0f)))
        val s2 = stroke(width = 5f, points = listOf(WorldPoint(0f, 0f), WorldPoint(100f, 0f))).copy(id = "s2")
        val unk = UnknownElement(id = "u1")

        val list = listOf(s1, s2, unk)
        val hit = topHit(list, Offset(50f, 0f), tolerance = 6f)
        assertEquals("s2", hit?.id)

        val miss = topHit(listOf(unk), Offset(50f, 0f), tolerance = 6f)
        assertNull(miss)
    }

    @Test
    fun movedDrawingHitsAndBoxesAtItsOffsetPosition() {
        val s = stroke(width = 4f, points = listOf(WorldPoint(10f, 10f), WorldPoint(50f, 10f)), offsetX = 10f, offsetY = 20f)
        assertTrue(hitTestStroke(Offset(40f, 30f), s, tolerance = 2f))

        val box = boundingBox(s)
        assertEquals(Rect(20f, 30f, 60f, 30f), box)
    }

    @Test
    fun simplifyKeepsFirstAndLastPoint() {
        val points = listOf(
            WorldPoint(0f, 0f),
            WorldPoint(0.2f, 0.1f),
            WorldPoint(0.4f, 0.2f),
            WorldPoint(5f, 5f),
            WorldPoint(5.1f, 5.2f),
            WorldPoint(10f, 10f)
        )
        val simplified = simplifyPoints(points, 1.5f)
        assertTrue(simplified.size < points.size)
        assertEquals(WorldPoint(0f, 0f), simplified.first())
        assertEquals(WorldPoint(10f, 10f), simplified.last())
    }
}
