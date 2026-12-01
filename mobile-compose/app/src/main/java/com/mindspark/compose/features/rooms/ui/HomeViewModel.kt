package com.mindspark.compose.features.rooms.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mindspark.compose.MindSparkApplication
import com.mindspark.compose.core.network.apiErrorBody
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.logic.sanitizeJoinCode
import com.mindspark.compose.features.rooms.model.Room
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class HomeViewModel(private val repository: RoomRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _limitAlert = MutableStateFlow<LimitAlert?>(null)
    val limitAlert: StateFlow<LimitAlert?> = _limitAlert.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _navigateToRoom = MutableStateFlow<String?>(null)
    val navigateToRoom: StateFlow<String?> = _navigateToRoom.asStateFlow()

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
        if (_uiState.value !is HomeUiState.Success) {
            _uiState.value = HomeUiState.Loading
        }
        viewModelScope.launch {
            try {
                val rooms = repository.listRooms()
                _uiState.value = HomeUiState.Success(rooms)
            } catch (e: HttpException) {
                _uiState.value = HomeUiState.Error(e.message ?: "Failed to load rooms", isConnection = false)
            } catch (e: IOException) {
                _uiState.value = HomeUiState.Error(e.message ?: "Network error", isConnection = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = HomeUiState.Error(e.message ?: "Unexpected error", isConnection = false)
            }
        }
    }

    fun create(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        _limitAlert.value = null
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                val room = repository.createRoom(trimmed)
                val current = (_uiState.value as? HomeUiState.Success)?.rooms ?: emptyList()
                _uiState.value = HomeUiState.Success(current + room)
            } catch (e: HttpException) {
                val err = apiErrorBody(e)
                if (e.code() == 403 && err?.code == "ROOM_LIMIT_REACHED") {
                    val cur = err.current ?: 0
                    val lim = err.limit ?: 0
                    val msg = err.message ?: "Room limit reached ($cur/$lim active rooms)."
                    _limitAlert.value = LimitAlert(current = cur, limit = lim, message = msg)
                } else {
                    _message.value = "Failed to create room"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "Failed to create room"
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun join(code: String) {
        val sanitized = sanitizeJoinCode(code)
        if (sanitized.isBlank()) return
        _limitAlert.value = null
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                val room = repository.joinByCode(sanitized)
                val current = (_uiState.value as? HomeUiState.Success)?.rooms ?: emptyList()
                val updated = if (current.any { it.id == room.id }) current else current + room
                _uiState.value = HomeUiState.Success(updated)
                _navigateToRoom.value = room.id
            } catch (e: HttpException) {
                val err = apiErrorBody(e)
                if (e.code() == 403 && err?.code == "PARTICIPANT_LIMIT_REACHED") {
                    val cur = err.current ?: 0
                    val lim = err.limit ?: 0
                    _message.value = err.message ?: "This room has reached its host's participant limit ($cur/$lim)."
                } else {
                    _message.value = "That invitation code is not available"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "That invitation code is not available"
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun delete(room: Room) {
        viewModelScope.launch {
            try {
                repository.deleteRoom(room.id)
                val current = (_uiState.value as? HomeUiState.Success)?.rooms ?: emptyList()
                _uiState.value = HomeUiState.Success(current.filterNot { it.id == room.id })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "Failed to delete room"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun messageShown() = clearMessage()

    fun clearLimitAlert() {
        _limitAlert.value = null
    }

    fun open(room: Room) {
        _navigateToRoom.value = room.id
    }

    fun consumeNavigation() {
        _navigateToRoom.value = null
    }

    fun navigated() = consumeNavigation()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindSparkApplication
                HomeViewModel(app.container.roomRepository)
            }
        }
    }
}
