package com.mindspark.compose.features.media

import com.mindspark.compose.features.media.logic.CanvasImageMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasImageMathTest {

    @Test
    fun `initialImageSize keeps aspect ratio with long side 240 and clamps 60 to 1200`() {
        assertEquals(240 to 120, CanvasImageMath.initialImageSize(4000, 2000))
        assertEquals(80 to 240, CanvasImageMath.initialImageSize(1000, 3000))
        assertEquals(240 to 180, CanvasImageMath.initialImageSize(0, 0))
        assertEquals(240 to 180, CanvasImageMath.initialImageSize(-10, 100))
        // Small square: ratio 1 -> 240x240, but if we test clamp:
        assertEquals(240 to 240, CanvasImageMath.initialImageSize(10, 10))
        // Extreme aspect ratio: 10000 x 100 -> ratio 100 -> 240 x 2 -> clamped to 240 x 60
        assertEquals(240 to 60, CanvasImageMath.initialImageSize(10000, 100))
    }

    @Test
    fun `clampImagePosition clamps top-left within 1000x500 world`() {
        assertEquals(0 to 380, CanvasImageMath.clampImagePosition(-5f, 900f, 240, 120))
        assertEquals(760 to 380, CanvasImageMath.clampImagePosition(999f, 500f, 240, 120))
        assertEquals(0 to 0, CanvasImageMath.clampImagePosition(50f, 50f, 1200, 600))
    }

    @Test
    fun `resizeImage clamps each side between 60 and 1200`() {
        assertEquals(60 to 60, CanvasImageMath.resizeImage(100, 100, -80f, -80f))
        assertEquals(1200 to 1200, CanvasImageMath.resizeImage(1000, 1000, 500f, 500f))
        assertEquals(300 to 200, CanvasImageMath.resizeImage(240, 180, 60.4f, 19.6f))
    }

    @Test
    fun `canEraseImage allows owner or uploader only`() {
        assertTrue(CanvasImageMath.canEraseImage(isOwner = true, uploaderId = 2L, myId = 99L))
        assertTrue(CanvasImageMath.canEraseImage(isOwner = false, uploaderId = 2L, myId = 2L))
        assertFalse(CanvasImageMath.canEraseImage(isOwner = false, uploaderId = 2L, myId = 99L))
        assertFalse(CanvasImageMath.canEraseImage(isOwner = false, uploaderId = null, myId = 99L))
        assertFalse(CanvasImageMath.canEraseImage(isOwner = false, uploaderId = 2L, myId = null))
    }
}
