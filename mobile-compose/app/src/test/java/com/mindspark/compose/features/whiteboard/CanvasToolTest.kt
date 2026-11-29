package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.logic.toolAllowsCardGestures
import com.mindspark.compose.features.whiteboard.logic.toolUsesOneFingerPan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasToolTest {

    @Test
    fun toolUsesOneFingerPanOnlyForHand() {
        assertTrue(toolUsesOneFingerPan(CanvasTool.Hand))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Select))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Pen))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Highlighter))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Shapes))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Idea))
        assertFalse(toolUsesOneFingerPan(CanvasTool.Eraser))
    }

    @Test
    fun toolAllowsCardGesturesCorrectly() {
        assertTrue(toolAllowsCardGestures(CanvasTool.Hand))
        assertTrue(toolAllowsCardGestures(CanvasTool.Select))
        assertTrue(toolAllowsCardGestures(CanvasTool.Idea))

        assertFalse(toolAllowsCardGestures(CanvasTool.Pen))
        assertFalse(toolAllowsCardGestures(CanvasTool.Highlighter))
        assertFalse(toolAllowsCardGestures(CanvasTool.Shapes))
        assertFalse(toolAllowsCardGestures(CanvasTool.Eraser))
    }
}
