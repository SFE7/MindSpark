package com.mindspark.compose.features.sessions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.ExportedFile
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

sealed interface SessionDetailUiState {
    data object Loading : SessionDetailUiState
    data class Success(val detail: SessionSnapshotDetail) : SessionDetailUiState
    data class Error(val message: String) : SessionDetailUiState
}

class SessionDetailViewModel(
    private val snapshotId: String,
    private val repository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SessionDetailUiState>(SessionDetailUiState.Loading)
    val uiState: StateFlow<SessionDetailUiState> = _uiState.asStateFlow()

    private val _exportedFile = MutableStateFlow<ExportedFile?>(null)
    val exportedFile: StateFlow<ExportedFile?> = _exportedFile.asStateFlow()

    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = SessionDetailUiState.Loading
            try {
                _uiState.value = SessionDetailUiState.Success(repository.get(snapshotId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.value = SessionDetailUiState.Error("Failed to load session report (${e.code()})")
            } catch (_: IOException) {
                _uiState.value = SessionDetailUiState.Error("Connection error while loading report")
            } catch (e: Exception) {
                _uiState.value = SessionDetailUiState.Error("Failed to parse report: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun export(format: ExportFormat) {
        if (_exporting.value) return
        viewModelScope.launch {
            _exporting.value = true
            _actionError.value = null
            try {
                _exportedFile.value = repository.exportSnapshot(snapshotId, format)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _actionError.value = "Export failed (${e.code()})"
            } catch (_: IOException) {
                _actionError.value = "Connection error while exporting"
            } finally {
                _exporting.value = false
            }
        }
    }

    fun exportHandled() {
        _exportedFile.value = null
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun delete() {
        viewModelScope.launch {
            _actionError.value = null
            try {
                repository.delete(snapshotId)
                _deleted.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _actionError.value = if (e.code() == 403) {
                    "You do not have permission to delete this snapshot."
                } else {
                    "Failed to delete snapshot (${e.code()})."
                }
            } catch (_: IOException) {
                _actionError.value = "Connection error while deleting snapshot."
            }
        }
    }

    class Factory(
        private val snapshotId: String,
        private val repository: SessionRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SessionDetailViewModel(snapshotId, repository) as T
        }
    }
}
