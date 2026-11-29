package com.mindspark.compose.features.whiteboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mindspark.compose.MindSparkApplication
import com.mindspark.compose.features.whiteboard.data.CommentRepository
import com.mindspark.compose.features.whiteboard.model.CommentItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CommentRemoteEvent {
    data class Created(val ideaId: String, val comment: CommentItem) : CommentRemoteEvent
    data class Updated(val ideaId: String, val comment: CommentItem) : CommentRemoteEvent
    data class Deleted(val ideaId: String, val commentId: String) : CommentRemoteEvent
}

data class CommentsUiState(
    val comments: List<CommentItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

class CommentsViewModel(
    val ideaId: String,
    private val repository: CommentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommentsUiState(loading = true))
    val uiState: StateFlow<CommentsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val list = repository.list(ideaId)
                _uiState.update { it.copy(comments = list, loading = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(loading = false, error = e.message ?: "Failed to load comments") }
            }
        }
    }

    fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return

        viewModelScope.launch {
            try {
                val created = repository.add(ideaId, trimmed)
                _uiState.update { curr ->
                    if (curr.comments.any { it.id == created.id }) curr
                    else curr.copy(comments = curr.comments + created)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(error = e.message ?: "Failed to add comment") }
            }
        }
    }

    fun reply(parentId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return

        viewModelScope.launch {
            try {
                val created = repository.reply(parentId, trimmed)
                _uiState.update { curr ->
                    val updatedList = curr.comments.map { parent ->
                        if (parent.id == parentId) {
                            if (parent.replies.any { it.id == created.id }) parent
                            else parent.copy(replies = parent.replies + created)
                        } else parent
                    }
                    curr.copy(comments = updatedList)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(error = e.message ?: "Failed to reply") }
            }
        }
    }

    fun edit(id: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return

        viewModelScope.launch {
            try {
                val updated = repository.edit(id, trimmed)
                _uiState.update { curr ->
                    val updatedComments = curr.comments.map { comment ->
                        if (comment.id == id) {
                            updated.copy(replies = comment.replies)
                        } else {
                            val updatedReplies = comment.replies.map { if (it.id == id) updated else it }
                            comment.copy(replies = updatedReplies)
                        }
                    }
                    curr.copy(comments = updatedComments)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(error = e.message ?: "Failed to edit comment") }
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                repository.delete(id)
                _uiState.update { curr ->
                    val filtered = curr.comments
                        .filterNot { it.id == id }
                        .map { it.copy(replies = it.replies.filterNot { r -> r.id == id }) }
                    curr.copy(comments = filtered)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(error = e.message ?: "Failed to delete comment") }
            }
        }
    }

    fun applyRemote(event: CommentRemoteEvent) {
        when (event) {
            is CommentRemoteEvent.Created -> {
                if (event.ideaId != ideaId) return
                val newComment = event.comment
                _uiState.update { curr ->
                    if (newComment.parentId == null) {
                        if (curr.comments.any { it.id == newComment.id }) curr
                        else curr.copy(comments = curr.comments + newComment)
                    } else {
                        val updated = curr.comments.map { parent ->
                            if (parent.id == newComment.parentId) {
                                if (parent.replies.any { it.id == newComment.id }) parent
                                else parent.copy(replies = parent.replies + newComment)
                            } else parent
                        }
                        curr.copy(comments = updated)
                    }
                }
            }
            is CommentRemoteEvent.Updated -> {
                if (event.ideaId != ideaId) return
                val updated = event.comment
                _uiState.update { curr ->
                    val updatedComments = curr.comments.map { comment ->
                        if (comment.id == updated.id) {
                            updated.copy(replies = comment.replies)
                        } else {
                            val updatedReplies = comment.replies.map { if (it.id == updated.id) updated else it }
                            comment.copy(replies = updatedReplies)
                        }
                    }
                    curr.copy(comments = updatedComments)
                }
            }
            is CommentRemoteEvent.Deleted -> {
                if (event.ideaId != ideaId) return
                val targetId = event.commentId
                _uiState.update { curr ->
                    val filtered = curr.comments
                        .filterNot { it.id == targetId }
                        .map { it.copy(replies = it.replies.filterNot { r -> r.id == targetId }) }
                    curr.copy(comments = filtered)
                }
            }
        }
    }

    fun canEditOrDelete(comment: CommentItem, currentUserId: Long?, canEdit: Boolean): Boolean {
        return canEdit && currentUserId != null && comment.author?.id == currentUserId
    }

    companion object {
        fun provideFactory(ideaId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindSparkApplication
                CommentsViewModel(
                    ideaId = ideaId,
                    repository = app.container.commentRepository
                )
            }
        }
    }
}
