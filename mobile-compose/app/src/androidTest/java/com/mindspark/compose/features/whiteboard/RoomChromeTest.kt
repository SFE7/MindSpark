package com.mindspark.compose.features.whiteboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.features.whiteboard.ui.RoomBanner
import com.mindspark.compose.features.whiteboard.ui.RoomStatusStrip
import com.mindspark.compose.features.whiteboard.ui.RoomTopBar
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomChromeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun topBarAndStatusStripFitAt360DpWith40CharName() {
        val longName = "A".repeat(40)
        composeTestRule.setContent {
            MindSparkTheme {
                Column(modifier = Modifier.width(360.dp)) {
                    RoomTopBar(
                        roomName = longName,
                        participantCount = 4,
                        onBack = {},
                        onOpenAi = {},
                        onOpenParticipants = {},
                        menuContent = {}
                    )
                    RoomStatusStrip(
                        invitationCode = "LD65SS",
                        wsConnected = true,
                        isClosed = true,
                        isOffline = false,
                        onCopyCode = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("AI Assistant").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Participants").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Room options").assertIsDisplayed()
        composeTestRule.onNodeWithText("LD65SS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Closed (read-only)").assertIsDisplayed()
    }

    @Test
    fun closedAndOfflineBannersRender() {
        composeTestRule.setContent {
            MindSparkTheme {
                Column(modifier = Modifier.width(360.dp)) {
                    RoomBanner(isClosed = true, isOffline = false, isOwner = false)
                    RoomBanner(isClosed = false, isOffline = true, isOwner = false)
                }
            }
        }

        composeTestRule.onNodeWithText("Closed (read-only)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Room offline: the owner has left").assertIsDisplayed()
    }
}
