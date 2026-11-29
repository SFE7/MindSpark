package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.whiteboard.data.CommentRepository
import com.mindspark.compose.features.whiteboard.model.CommentItem
import com.mindspark.compose.features.whiteboard.ui.CommentsSheet
import com.mindspark.compose.features.whiteboard.ui.CommentsViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommentsSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeCommentRepo(val comments: List<CommentItem>) : CommentRepository {
        override suspend fun list(ideaId: String): List<CommentItem> = comments
        override suspend fun add(ideaId: String, text: String): CommentItem = throw NotImplementedError()
        override suspend fun reply(commentId: String, text: String): CommentItem = throw NotImplementedError()
        override suspend fun edit(id: String, text: String): CommentItem = throw NotImplementedError()
        override suspend fun delete(id: String) = throw NotImplementedError()
    }

    @Test
    fun openingSheetForIdeaAAndThenIdeaBShowsCorrectComments() {
        val commentsA = listOf(
            CommentItem(id = "cA", ideaId = "ideaA", content = "Comment on Idea A", author = UserDto(1L, "userA"))
        )
        val commentsB = listOf(
            CommentItem(id = "cB", ideaId = "ideaB", content = "Comment on Idea B", author = UserDto(2L, "userB"))
        )

        val vmA = CommentsViewModel("ideaA", FakeCommentRepo(commentsA))
        val vmB = CommentsViewModel("ideaB", FakeCommentRepo(commentsB))

        composeTestRule.setContent {
            CommentsSheet(
                ideaId = "ideaA",
                ideaTitle = "Idea A",
                canEdit = true,
                currentUserId = 1L,
                onDismiss = {},
                viewModel = vmA
            )
        }

        composeTestRule.onNodeWithText("Idea A").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comment on Idea A").assertIsDisplayed()

        // Switch to Idea B
        composeTestRule.setContent {
            CommentsSheet(
                ideaId = "ideaB",
                ideaTitle = "Idea B",
                canEdit = true,
                currentUserId = 1L,
                onDismiss = {},
                viewModel = vmB
            )
        }

        composeTestRule.onNodeWithText("Idea B").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comment on Idea B").assertIsDisplayed()
    }

    @Test
    fun whenCanEditFalseInputRowNotDisplayed() {
        val vm = CommentsViewModel("ideaA", FakeCommentRepo(emptyList()))

        composeTestRule.setContent {
            CommentsSheet(
                ideaId = "ideaA",
                ideaTitle = "Idea A",
                canEdit = false,
                currentUserId = 1L,
                onDismiss = {},
                viewModel = vm
            )
        }

        composeTestRule.onNodeWithTag("CommentInput").assertDoesNotExist()
    }
}
