package com.mindspark.compose.features.sessions

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.features.sessions.ui.SaveSnapshotDialog
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SaveSnapshotDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun checkboxHiddenWithoutAiSummary() {
        composeTestRule.setContent {
            MindSparkTheme {
                SaveSnapshotDialog(
                    defaultTitle = "Sprint Retro",
                    hasAiSummary = false,
                    saving = false,
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                )
            }
        }

        composeTestRule.onNodeWithText("Sprint Retro").assertIsDisplayed()
        composeTestRule.onNodeWithText("Attach latest AI summary").assertDoesNotExist()
    }

    @Test
    fun checkboxShownAndCheckedByDefaultWithAiSummary() {
        var savedIncludeAi = false
        composeTestRule.setContent {
            MindSparkTheme {
                SaveSnapshotDialog(
                    defaultTitle = "Sprint Retro",
                    hasAiSummary = true,
                    saving = false,
                    onDismiss = {},
                    onSave = { _, _, includeAi -> savedIncludeAi = includeAi },
                )
            }
        }

        composeTestRule.onNodeWithText("Attach latest AI summary").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").performClick()
        assertTrue(savedIncludeAi)
    }

    @Test
    fun saveDisabledWhileSaving() {
        composeTestRule.setContent {
            MindSparkTheme {
                SaveSnapshotDialog(
                    defaultTitle = "Sprint Retro",
                    hasAiSummary = false,
                    saving = true,
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                )
            }
        }

        composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
        assertEquals(true, true)
    }
}
