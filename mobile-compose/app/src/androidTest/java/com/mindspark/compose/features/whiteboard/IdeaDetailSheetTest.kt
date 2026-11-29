package com.mindspark.compose.features.whiteboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.IdeaDetailSheet
import com.mindspark.compose.features.whiteboard.ui.widgets.IdeaCard
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IdeaDetailSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleIdea = Idea(
        id = "idea-1",
        author = UserDto(2L, "alice", "alice@example.com"),
        title = "Cosmic Idea",
        description = "Ship dark mode",
        voteCount = 4,
        voted = false
    )

    @Test
    fun tappingCardOpensDetailSheet_andStepperHiddenWhenNoPool() {
        composeTestRule.setContent {
            MindSparkTheme {
                var showSheet by remember { mutableStateOf(false) }
                IdeaCard(
                    idea = sampleIdea,
                    gesturesEnabled = true,
                    tapEnabled = true,
                    onClick = { showSheet = true }
                )
                if (showSheet) {
                    IdeaDetailSheet(
                        idea = sampleIdea,
                        canEdit = true,
                        isAuthor = false,
                        isRoomOwner = false,
                        activePool = null,
                        onDismiss = { showSheet = false },
                        onToggleVote = {},
                        onPoolAddVote = {},
                        onPoolRemoveVote = {},
                        onEdit = {},
                        onDelete = {},
                        onComments = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Cosmic Idea").performClick()
        composeTestRule.onNodeWithText("Ship dark mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("Edit").assertDoesNotExist()
        composeTestRule.onNodeWithText("\uD83D\uDDF3 0").assertDoesNotExist()
    }

    @Test
    fun whenClosedRoom_actionsAreDisabledAndPoolStepperShownWhenOpenPool() {
        val openPool = VotePool(
            id = "p1",
            roomId = "r1",
            title = "Top",
            votesPerParticipant = 3,
            allowMultipleVotesPerIdea = true,
            status = "OPEN",
            myVotesUsed = 1,
            myVotesRemaining = 2,
            myVotesByIdeaId = mapOf("idea-1" to 1)
        )

        composeTestRule.setContent {
            MindSparkTheme {
                IdeaDetailSheet(
                    idea = sampleIdea,
                    canEdit = false,
                    isAuthor = true,
                    isRoomOwner = true,
                    activePool = openPool,
                    onDismiss = {},
                    onToggleVote = {},
                    onPoolAddVote = {},
                    onPoolRemoveVote = {},
                    onEdit = {},
                    onDelete = {},
                    onComments = {}
                )
            }
        }

        composeTestRule.onNodeWithText("\uD83D\uDDF3 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("\u25B2 4").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Edit").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Delete").assertIsNotEnabled()
    }
}
