package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.PositionGuard
import com.mindspark.compose.features.whiteboard.model.DrawingElement
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionGuardTest {

    @Test
    fun rf6_serverCoordsAreIgnoredWhileMoveIsSavingOrJustSaved() {
        val guard = PositionGuard()
        guard.trackConfirmedPosition("idea:i1", 50.0, 50.0)

        // Drop at 200, 100
        val seq = guard.registerDrop("idea:i1", 200.0, 100.0)

        // While saving, server response with old coords (50, 50) is overridden with (200, 100)
        val serverIdeas = listOf(Idea(id = "i1", x = 50.0, y = 50.0))
        var applied = guard.applyIdeas(serverIdeas)
        assertEquals(200.0, applied[0].x!!, 0.001)
        assertEquals(100.0, applied[0].y!!, 0.001)

        // Save succeeds
        assertTrue(guard.onSaveSuccess("idea:i1", seq))

        // Poll immediately returned before clear generation
        applied = guard.applyIdeas(serverIdeas)
        assertEquals(200.0, applied[0].x!!, 0.001)
        assertEquals(100.0, applied[0].y!!, 0.001)

        // Advance poll generations and notify
        guard.nextPollGeneration()
        guard.nextPollGeneration()
        guard.onPollReceived(guard.getPollGeneration())

        // Now server coordinates or updated coordinates are accepted
        val updatedServerIdeas = listOf(Idea(id = "i1", x = 200.0, y = 100.0))
        applied = guard.applyIdeas(updatedServerIdeas)
        assertEquals(200.0, applied[0].x!!, 0.001)
        assertEquals(100.0, applied[0].y!!, 0.001)
    }

    @Test
    fun sameGuardProtectsDrawingOffsets() {
        val guard = PositionGuard()
        val seq = guard.registerDrop("drawing:d1", 15.0, 25.0)

        val elements: List<DrawingElement> = listOf(
            ShapeElement(
                id = "d1",
                authorId = 1L,
                kind = "rectangle",
                color = "#273b3b",
                x = 0f,
                y = 0f,
                width = 50f,
                height = 50f,
                offsetX = 0f,
                offsetY = 0f,
                strokeWidth = 2f,
                opacity = 1f
            )
        )

        val applied = guard.applyDrawings(elements)
        val shape = applied[0] as ShapeElement
        assertEquals(15.0f, shape.offsetX, 0.001f)
        assertEquals(25.0f, shape.offsetY, 0.001f)
    }

    @Test
    fun failedSaveRollsBackToPreviousPosition() {
        val guard = PositionGuard()
        guard.trackConfirmedPosition("idea:i1", 50.0, 50.0)

        val seq = guard.registerDrop("idea:i1", 200.0, 100.0)
        val rollback = guard.onSaveFailure("idea:i1", seq)

        assertNotNull(rollback)
        assertEquals(50.0, rollback!!.first, 0.001)
        assertEquals(50.0, rollback.second, 0.001)
    }

    @Test
    fun guardProtectsCanvasImageGeometryUntilLaterSync() {
        val guard = PositionGuard()
        val seq = guard.registerDrop("image:img1", 300.0, 200.0)
        val serverImages = listOf(
            com.mindspark.compose.features.media.model.CanvasImage(
                id = "img1",
                roomId = "r1",
                mediaId = "m1",
                contentType = "image/png",
                x = 10.0,
                y = 20.0,
                width = 240.0,
                height = 180.0,
            )
        )
        var applied = guard.applyImages(serverImages)
        assertEquals(300.0, applied[0].x, 0.001)
        assertEquals(200.0, applied[0].y, 0.001)

        assertTrue(guard.onSaveSuccess("image:img1", seq))
        applied = guard.applyImages(serverImages)
        assertEquals(300.0, applied[0].x, 0.001)

        guard.nextPollGeneration()
        guard.nextPollGeneration()
        guard.onPollReceived(guard.getPollGeneration())

        applied = guard.applyImages(serverImages)
        assertEquals(10.0, applied[0].x, 0.001)
        assertEquals(20.0, applied[0].y, 0.001)
    }
}
