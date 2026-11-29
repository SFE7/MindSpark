package com.mindspark.compose.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.BuildConfig
import com.mindspark.compose.features.rooms.ui.HomeScreenContent
import com.mindspark.compose.features.rooms.ui.HomeUiState
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConnectionErrorViewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun connectionErrorView_showsHostIp_andCallsOnRetryOnTap() {
        var retryTapped = false

        composeTestRule.setContent {
            MindSparkTheme {
                ConnectionErrorView(
                    hostIp = "192.168.1.100",
                    onRetry = { retryTapped = true }
                )
            }
        }

        composeTestRule.onNodeWithText("192.168.1.100", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").performClick()
        assertTrue(retryTapped)
    }

    @Test
    fun home_showsConnectionErrorView_whenIsConnectionTrue() {
        var retryTapped = false

        composeTestRule.setContent {
            MindSparkTheme {
                HomeScreenContent(
                    uiState = HomeUiState.Error("Network error", isConnection = true),
                    currentUserId = 1L,
                    username = "ilyes",
                    onRefresh = { retryTapped = true },
                    onCreate = {},
                    onJoin = {},
                    onOpenRoom = {},
                    onDeleteRoom = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText(BuildConfig.HOST_IP, substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").performClick()
        assertTrue(retryTapped)
    }

    @Test
    fun home_showsPlainError_whenIsConnectionFalse() {
        composeTestRule.setContent {
            MindSparkTheme {
                HomeScreenContent(
                    uiState = HomeUiState.Error("Server error (500)", isConnection = false),
                    currentUserId = 1L,
                    username = "ilyes",
                    onRefresh = {},
                    onCreate = {},
                    onJoin = {},
                    onOpenRoom = {},
                    onDeleteRoom = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Server error (500)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cannot connect to server at", substring = true).assertDoesNotExist()
    }

    @Test
    fun home_showsEmptyText_whenRoomsEmpty() {
        composeTestRule.setContent {
            MindSparkTheme {
                HomeScreenContent(
                    uiState = HomeUiState.Success(emptyList()),
                    currentUserId = 1L,
                    username = "ilyes",
                    onRefresh = {},
                    onCreate = {},
                    onJoin = {},
                    onOpenRoom = {},
                    onDeleteRoom = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Your rooms will appear here after you create one", substring = true).assertIsDisplayed()
    }
}
