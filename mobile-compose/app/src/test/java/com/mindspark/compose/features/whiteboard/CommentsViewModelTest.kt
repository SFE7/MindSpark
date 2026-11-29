package com.mindspark.compose.features.whiteboard.ui

import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.whiteboard.data.CommentRepository
import com.mindspark.compose.features.whiteboard.model.CommentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class TestCommentRepository : CommentRepository {
        val comments = mutableListOf<CommentItem>()
        var addCalledWith: Pair<String, String>? = null
        var replyCalledWith: Pair<String, String>? = null
        var editCalledWith: Pair<String, String>? = null
        var deleteCalledWith: String? = null

        override suspend fun list(ideaId: String): List<CommentItem> = comments

        override suspend fun add(ideaId: String, text: String): CommentItem {
            addCalledWith = Pair(ideaId, text)
            val newComment = CommentItem(
                id = "c-new-${comments.size + 1}",
                ideaId = ideaId,
                author = UserDto(id = 1L, username = "me"),
                content = text,
                text = text
            )
            comments.add(newComment)
            return newComment
        }

        override suspend fun reply(commentId: String, text: String): CommentItem {
            replyCalledWith = Pair(commentId, text)
            val newReply = CommentItem(
                id = "r-new-${System.currentTimeMillis()}",
                ideaId = "idea-1",
                author = UserDto(id = 1L, username = "me"),
                content = text,
                text = text,
                parentId = commentId
            )
            // Add reply to target parent
            val idx = comments.indexOfFirst { it.id == commentId }
            if (idx != -1) {
                val parent = comments[idx]
                comments[idx] = parent.copy(replies = parent.replies + newReply)
            }
            return newReply
        }

        override suspend fun edit(id: String, text: String): CommentItem {
            editCalledWith = Pair(id, text)
            val updated = CommentItem(
                id = id,
                ideaId = "idea-1",
                author = UserDto(id = 1L, username = "me"),
                content = text,
                text = text
            )
            return updated
        }

        override suspend fun delete(id: String) {
            deleteCalledWith = id
            comments.removeIf { it.id == id }
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun commentsAndRepliesRenderInServerOrder() = runTest {
        val repo = TestCommentRepository()
        val c1 = CommentItem(
            id = "c1",
            ideaId = "idea-1",
            content = "First comment",
            replies = listOf(
                CommentItem(id = "r1", ideaId = "idea-1", parentId = "c1", content = "Reply 1"),
                CommentItem(id = "r2", ideaId = "idea-1", parentId = "c1", content = "Reply 2")
            )
        )
        val c2 = CommentItem(id = "c2", ideaId = "idea-1", content = "Second comment")
        repo.comments.addAll(listOf(c1, c2))

        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(2, state.comments.size)
        assertEquals("c1", state.comments[0].id)
        assertEquals(2, state.comments[0].replies.size)
        assertEquals("r1", state.comments[0].replies[0].id)
        assertEquals("r2", state.comments[0].replies[1].id)
        assertEquals("c2", state.comments[1].id)
    }

    @Test
    fun replyCallsRepositoryWithParentId() = runTest {
        val repo = TestCommentRepository()
        val c1 = CommentItem(id = "c1", ideaId = "idea-1", content = "First")
        repo.comments.add(c1)

        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        vm.reply("c1", "My reply")
        advanceUntilIdle()

        assertEquals("c1", repo.replyCalledWith?.first)
        assertEquals("My reply", repo.replyCalledWith?.second)
    }

    @Test
    fun textIsTrimmedAndEmptyTextIsNotSent() = runTest {
        val repo = TestCommentRepository()
        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        vm.add("   ")
        advanceUntilIdle()
        assertNull(repo.addCalledWith)

        vm.reply("c1", "  ")
        advanceUntilIdle()
        assertNull(repo.replyCalledWith)

        vm.edit("c1", " ")
        advanceUntilIdle()
        assertNull(repo.editCalledWith)

        vm.add("  Valid comment  ")
        advanceUntilIdle()
        assertEquals("Valid comment", repo.addCalledWith?.second)
    }

    @Test
    fun textExceeding2000CharactersIsRejectedOrTruncated() = runTest {
        val repo = TestCommentRepository()
        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        val longText = "a".repeat(2001)
        vm.add(longText)
        advanceUntilIdle()

        // Should not be sent or trimmed to 2000 max
        assertTrue(repo.addCalledWith == null || repo.addCalledWith?.second?.length!! <= 2000)
    }

    @Test
    fun canEditOrDeleteIsOnlyTrueForOwnCommentWhenCanEditIsTrue() {
        val me = 1L
        val other = 2L
        val ownComment = CommentItem(id = "c1", author = UserDto(id = me, username = "me"))
        val otherComment = CommentItem(id = "c2", author = UserDto(id = other, username = "other"))

        val vm = CommentsViewModel(ideaId = "idea-1", repository = TestCommentRepository())

        assertTrue(vm.canEditOrDelete(ownComment, currentUserId = me, canEdit = true))
        assertFalse(vm.canEditOrDelete(ownComment, currentUserId = me, canEdit = false))
        assertFalse(vm.canEditOrDelete(otherComment, currentUserId = me, canEdit = true))
        assertFalse(vm.canEditOrDelete(ownComment, currentUserId = null, canEdit = true))
    }

    @Test
    fun remoteCommentCreatedForThisIdeaIsAddedOnceAndDeduplicated() = runTest {
        val repo = TestCommentRepository()
        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        val incoming = CommentItem(id = "c-remote-1", ideaId = "idea-1", content = "Remote comment")
        val event = CommentRemoteEvent.Created(ideaId = "idea-1", comment = incoming)

        vm.applyRemote(event)
        assertEquals(1, vm.uiState.value.comments.size)

        // Same event received twice -> still once
        vm.applyRemote(event)
        assertEquals(1, vm.uiState.value.comments.size)
        assertEquals("c-remote-1", vm.uiState.value.comments[0].id)
    }

    @Test
    fun remoteCommentDeletedRemovesIt() = runTest {
        val repo = TestCommentRepository()
        val c1 = CommentItem(id = "c1", ideaId = "idea-1", content = "Top")
        val c2 = CommentItem(
            id = "c2",
            ideaId = "idea-1",
            content = "Parent",
            replies = listOf(CommentItem(id = "r1", ideaId = "idea-1", parentId = "c2", content = "Reply"))
        )
        repo.comments.addAll(listOf(c1, c2))

        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        // Delete reply r1
        vm.applyRemote(CommentRemoteEvent.Deleted(ideaId = "idea-1", commentId = "r1"))
        assertEquals(2, vm.uiState.value.comments.size)
        assertEquals(0, vm.uiState.value.comments[1].replies.size)

        // Delete top comment c1
        vm.applyRemote(CommentRemoteEvent.Deleted(ideaId = "idea-1", commentId = "c1"))
        assertEquals(1, vm.uiState.value.comments.size)
        assertEquals("c2", vm.uiState.value.comments[0].id)
    }

    @Test
    fun remoteCommentUpdatedUpdatesContent() = runTest {
        val repo = TestCommentRepository()
        val c1 = CommentItem(id = "c1", ideaId = "idea-1", content = "Original")
        repo.comments.add(c1)

        val vm = CommentsViewModel(ideaId = "idea-1", repository = repo)
        advanceUntilIdle()

        val updated = c1.copy(content = "Edited")
        vm.applyRemote(CommentRemoteEvent.Updated(ideaId = "idea-1", comment = updated))

        assertEquals("Edited", vm.uiState.value.comments[0].content)
    }
}
