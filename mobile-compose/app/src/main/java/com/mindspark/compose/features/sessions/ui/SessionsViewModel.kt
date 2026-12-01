package com.mindspark.compose.features.sessions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

sealed interface SessionsUiState {
    data object Loading : SessionsUiState
    data class Success(val snapshots: List<SessionSnapshotSummary>) : SessionsUiState
    data class Error(val message: String) : SessionsUiState
}

class SessionsViewModel(
    private val repository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SessionsUiState>(SessionsUiState.Loading)
    val uiState: StateFlow<SessionsUiState> = _uiState.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _roomFilter = MutableStateFlow<String?>(null)
    val roomFilter: StateFlow<String?> = _roomFilter.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var searchJob: Job? = null
    private var skipNextEnterRefresh = true

    init {
        refresh()
    }

    fun onScreenEntered() {
        if (skipNextEnterRefresh) {
            skipNextEnterRefresh = false
            return
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (_uiState.value !is SessionsUiState.Success) {
                _uiState.value = SessionsUiState.Loading
            }
            try {
                val items = repository.list(_roomFilter.value, _query.value)
                _uiState.value = SessionsUiState.Success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.value = SessionsUiState.Error("Failed to load saved sessions (${e.code()})")
            } catch (_: IOException) {
                _uiState.value = SessionsUiState.Error("Connection error while loading sessions")
            } catch (e: Exception) {
                _uiState.value = SessionsUiState.Error("Failed to load sessions: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun setQuery(text: String) {
        _query.value = text
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            refresh()
        }
    }

    fun setRoomFilter(roomId: String?) {
        _roomFilter.value = roomId
        refresh()
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun delete(id: String) {
        val current = (_uiState.value as? SessionsUiState.Success)?.snapshots ?: return
        _uiState.value = SessionsUiState.Success(current.filterNot { it.id == id })
        _actionError.value = null

        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.value = SessionsUiState.Success(current)
                _actionError.value = if (e.code() == 403) {
                    "You do not have permission to delete this snapshot."
                } else {
                    "Failed to delete snapshot (${e.code()})."
                }
            } catch (_: IOException) {
                _uiState.value = SessionsUiState.Success(current)
                _actionError.value = "Connection error while deleting snapshot."
            }
        }
    }

    class Factory(private val repository: SessionRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SessionsViewModel(repository) as T
        }
    }
}
