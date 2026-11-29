package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_DRAW_COLOR
import com.mindspark.compose.features.whiteboard.logic.DEFAULT_IDEA_COLOR
import com.mindspark.compose.features.whiteboard.logic.colorFromHex
import com.mindspark.compose.features.whiteboard.logic.ideaCardBorder
import com.mindspark.compose.features.whiteboard.logic.ideaCardFill
import com.mindspark.compose.features.whiteboard.logic.palette
import com.mindspark.compose.features.whiteboard.logic.renderColor
import org.junit.Assert.assertEquals
import org.junit.Test

class PaletteTest {

    @Test
    fun palette_hasSixCosmicMidnightColorsInOrder() {
        assertEquals(
            listOf("Mist", "Periwinkle", "Coral", "Gold", "Mint", "Lilac"),
            palette.map { it.name }
        )
        assertEquals(
            listOf("#E2E8F0", "#6F82F2", "#FF9A8F", "#FFC83D", "#34D399", "#A78BFA"),
            palette.map { it.hex.uppercase() }
        )
    }

    @Test
    fun defaults_areMistAndPeriwinkle() {
        assertEquals("#E2E8F0", DEFAULT_DRAW_COLOR)
        assertEquals("#6F82F2", DEFAULT_IDEA_COLOR)
    }

    @Test
    fun renderColor_mapsLegacyInkToMist_andLeavesOthersUnchanged() {
        assertEquals("#E2E8F0", renderColor("#273B3B"))
        assertEquals("#E2E8F0", renderColor("#273b3b"))
        assertEquals("#6F82F2", renderColor("#6F82F2"))
    }

    @Test
    fun colorFromHex_invalidFallsBackToMist() {
        assertEquals(Color(0xFFE2E8F0), colorFromHex("nope"))
    }

    @Test
    fun ideaCardFill_andBorder_matchSpec() {
        val periwinkle = Color(0xFF6F82F2)
        val surface = Color(0xFF0D1438)
        val expectedFill = periwinkle.copy(alpha = 0.18f).compositeOver(surface)
        assertEquals(expectedFill, ideaCardFill("#6F82F2"))
        assertEquals(periwinkle.copy(alpha = 0.70f), ideaCardBorder("#6F82F2"))
    }
}
