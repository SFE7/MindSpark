package com.mindspark.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.ui.widgets.CanvasImageLayer
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CanvasImagesTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun selectedCanvasImageShowsDeleteAndResizeHandles() {
        var deletedId: String? = null
        val img = CanvasImage(
            id = "img-1",
            roomId = "r1",
            mediaId = "m1",
            contentType = "image/png",
            x = 100.0,
            y = 80.0,
            width = 240.0,
            height = 180.0,
            zIndex = 1,
            uploadedById = 1L,
        )

        rule.setContent {
            MindSparkTheme {
                Box(modifier = Modifier.requiredSize(1000.dp, 500.dp)) {
                    CanvasImageLayer(
                        images = listOf(img),
                        selectedId = "img-1",
                        tool = CanvasTool.Select,
                        canEdit = true,
                        roomId = "r1",
                        mediaRepo = null,
                        imageCache = null,
                        onSelect = {},
                        onDrag = { _, _, _ -> },
                        onResize = { _, _, _ -> },
                        onDrop = {},
                        onDiscard = {},
                        onDelete = { deletedId = it.id },
                    )
                }
            }
        }

        rule.onNodeWithTag("canvas_image_img-1").assertIsDisplayed()
        rule.onNodeWithTag("canvas_image_resize_img-1").assertIsDisplayed()
        rule.onNodeWithTag("canvas_image_delete_img-1").assertIsDisplayed().performClick()
        assertEquals("img-1", deletedId)
    }
}
