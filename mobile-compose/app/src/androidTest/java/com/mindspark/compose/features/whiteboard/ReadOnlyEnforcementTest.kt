package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.ui.widgets.ToolBar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadOnlyEnforcementTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun whenCanEditFalse_toolBarToolsExceptHandAreDisabled() {
        composeTestRule.setContent {
            ToolBar(
                currentTool = CanvasTool.Hand,
                onToolSelect = {},
                canUndo = true,
                canRedo = true,
                onUndo = {},
                onRedo = {},
                canEdit = false
            )
        }

        // Hand tool is enabled and displayed
        composeTestRule.onNodeWithContentDescription("Hand")
            .assertIsDisplayed()
            .assertHasClickAction()

        // Undo and Redo are disabled
        composeTestRule.onNodeWithContentDescription("Undo")
            .assertIsDisplayed()
            .assertIsNotEnabled()

        composeTestRule.onNodeWithContentDescription("Redo")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }
}
