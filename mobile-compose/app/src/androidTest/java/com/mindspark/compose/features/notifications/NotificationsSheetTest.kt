package com.mindspark.compose.features.notifications

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mindspark.compose.features.notifications.ui.BellButton
import com.mindspark.compose.features.notifications.ui.NotificationsSheetContent
import com.mindspark.compose.features.notifications.ui.NotificationsUiState
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Rule
import org.junit.Test

class NotificationsSheetTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun bellButton_capsBadgeAt99Plus() {
        rule.setContent {
            MindSparkTheme {
                BellButton(unread = 120, onClick = {})
            }
        }
        rule.onNodeWithText("99+").assertIsDisplayed()
    }

    @Test
    fun notificationsSheet_emptyStateShowsCaughtUp() {
        rule.setContent {
            MindSparkTheme {
                NotificationsSheetContent(
                    state = NotificationsUiState(),
                    onMarkAllRead = {},
                    onItemClick = {},
                    onDelete = {}
                )
            }
        }
        rule.onNodeWithText("Notifications").assertIsDisplayed()
        rule.onNodeWithText("You're all caught up!").assertIsDisplayed()
    }

    @Test
    fun notificationsSheet_errorWithEmptyItemsShowsErrorInsteadOfCaughtUp() {
        rule.setContent {
            MindSparkTheme {
                NotificationsSheetContent(
                    state = NotificationsUiState(error = "Connection error"),
                    onMarkAllRead = {},
                    onItemClick = {},
                    onDelete = {}
                )
            }
        }
        rule.onNodeWithText("Connection error").assertIsDisplayed()
        rule.onNodeWithText("You're all caught up!").assertDoesNotExist()
    }
}
