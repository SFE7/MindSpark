package com.mindspark.compose.features.whiteboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.features.whiteboard.logic.CARD_HEIGHT
import com.mindspark.compose.features.whiteboard.logic.CARD_WIDTH
import com.mindspark.compose.features.whiteboard.logic.ViewportState
import com.mindspark.compose.features.whiteboard.logic.renderColor
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.UnknownElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import com.mindspark.compose.features.whiteboard.ui.widgets.CanvasViewport
import com.mindspark.compose.features.whiteboard.ui.widgets.DrawingLayer
import com.mindspark.compose.features.whiteboard.ui.widgets.IdeaCard
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawingLayerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun rendersAllElementKindsAndEdgeCasesWithoutThrowing() {
        assertEquals("#E2E8F0", renderColor("#273b3b"))
        assertEquals(220f, CARD_WIDTH, 0.001f)
        assertEquals(120f, CARD_HEIGHT, 0.001f)

        val elements = listOf(
            StrokeElement(
                id = "s1",
                authorId = 1L,
                tool = "pen",
                color = "#273b3b",
                width = 5f,
                opacity = 1f,
                points = listOf(WorldPoint(10f, 10f), WorldPoint(20f, 20f), WorldPoint(30f, 30f)),
                offsetX = 0f,
                offsetY = 0f
            ),
            StrokeElement(
                id = "s2",
                authorId = 1L,
                tool = "highlighter",
                color = "#FFC83D",
                width = 30f,
                opacity = 0.35f,
                points = listOf(WorldPoint(50f, 50f), WorldPoint(100f, 50f)),
                offsetX = 0f,
                offsetY = 0f
            ),
            StrokeElement(
                id = "s3",
                authorId = 1L,
                tool = "pen",
                color = "#FF9A8F",
                width = 5f,
                opacity = 1f,
                points = listOf(WorldPoint(150f, 150f)),
                offsetX = 0f,
                offsetY = 0f
            ),
            StrokeElement(
                id = "s4",
                authorId = 1L,
                tool = "pen",
                color = "#34D399",
                width = 5f,
                opacity = 1f,
                points = listOf(WorldPoint(200f, 200f), WorldPoint(200f, 200f)),
                offsetX = 0f,
                offsetY = 0f
            ),
            ShapeElement(
                id = "sh1",
                authorId = 1L,
                kind = "rectangle",
                color = "#6F82F2",
                x = 10f,
                y = 10f,
                width = 60f,
                height = 40f,
                offsetX = 0f,
                offsetY = 0f,
                strokeWidth = 2f,
                opacity = 1f
            ),
            ShapeElement(
                id = "sh2",
                authorId = 1L,
                kind = "rectangle",
                color = "#6F82F2",
                x = 10f,
                y = 10f,
                width = 0f,
                height = 0f,
                offsetX = 0f,
                offsetY = 0f,
                strokeWidth = 2f,
                opacity = 1f
            ),
            ShapeElement(
                id = "sh3",
                authorId = 1L,
                kind = "circle",
                color = "#A78BFA",
                x = 100f,
                y = 100f,
                width = 50f,
                height = 50f,
                offsetX = 0f,
                offsetY = 0f,
                strokeWidth = 2f,
                opacity = 1f
            ),
            ShapeElement(
                id = "sh4",
                authorId = 1L,
                kind = "triangle",
                color = "#273b3b",
                x = 200f,
                y = 100f,
                width = 50f,
                height = 50f,
                offsetX = 0f,
                offsetY = 0f,
                strokeWidth = 2f,
                opacity = 1f
            ),
            UnknownElement(id = "u1")
        )

        composeTestRule.setContent {
            MindSparkTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    CanvasViewport(
                        viewport = ViewportState(scale = 1f, translation = Offset.Zero),
                        onViewportChange = {}
                    ) {
                        DrawingLayer(elements = elements)
                        IdeaCard(
                            idea = Idea(id = "i1", title = "Centered Idea", x = 500.0, y = 250.0),
                            gesturesEnabled = false,
                            modifier = Modifier.testTag("idea_card_i1")
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("world_box", useUnmergedTree = true)
            .assertWidthIsEqualTo(1000.dp)
            .assertHeightIsEqualTo(500.dp)

        composeTestRule.onNodeWithTag("idea_card_i1", useUnmergedTree = true)
            .assertWidthIsEqualTo(220.dp)
            .assertHeightIsEqualTo(120.dp)
    }
}
