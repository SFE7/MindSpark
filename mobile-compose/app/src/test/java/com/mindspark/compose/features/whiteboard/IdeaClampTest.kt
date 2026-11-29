package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.geometry.Offset
import com.mindspark.compose.features.whiteboard.logic.ViewportState
import com.mindspark.compose.features.whiteboard.logic.clampIdeaPosition
import com.mindspark.compose.features.whiteboard.logic.localDeltaToWorld
import com.mindspark.compose.features.whiteboard.logic.screenDeltaToWorld
import org.junit.Assert.assertEquals
import org.junit.Test

class IdeaClampTest {

    @Test
    fun rf2_deltaDividesByScaleAndDensity() {
        val vp = ViewportState(scale = 0.5f, translation = Offset.Zero)
        assertEquals(Offset(80f, 40f), screenDeltaToWorld(Offset(40f, 20f), vp, density = 1f))
        assertEquals(Offset(10f, 5f), screenDeltaToWorld(Offset(40f, 20f), vp.copy(scale = 4f), density = 1f))
    }

    @Test
    fun rf2_clampKeepsCardsInsideTheRules() {
        assertEquals(Pair(30, 480), clampIdeaPosition(-5f, 900f))
        assertEquals(Pair(970, 20), clampIdeaPosition(1200f, -1f))
    }

    @Test
    fun localDeltaDividesByDensityOnly() {
        assertEquals(Offset(10f, 5f), localDeltaToWorld(Offset(27.5f, 13.75f), density = 2.75f))
    }
}
