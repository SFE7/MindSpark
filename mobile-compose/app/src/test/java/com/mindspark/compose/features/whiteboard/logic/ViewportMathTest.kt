package com.mindspark.compose.features.whiteboard.logic

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportMathTest {
    @Test
    fun screenToWorld_basic() {
        val viewport = ViewportState(scale = 1f, translation = Offset.Zero)
        val density = 2f // typical screen density
        val screen = Offset(200f, 100f)
        val world = screenToWorld(screen, viewport, density)
        // world = screen / (scale * density) = screen / 2
        assertEquals(100f, world.x, 0.001f)
        assertEquals(50f, world.y, 0.001f)
    }

    @Test
    fun fitScale_calculatesCorrectScale() {
        val screenWidthPx = 1080f // e.g., 1080px width
        val density = 3f // 1080 / (1000 * 3) = 0.36
        val scale = fitScale(screenWidthPx, density)
        assertEquals(1080f / (1000f * 3f), scale, 0.0001f)
    }
}
