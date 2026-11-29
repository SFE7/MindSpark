package com.mindspark.compose.features.notifications.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.mindspark.compose.MindSparkApplication
import com.mindspark.compose.features.notifications.data.NotificationRepository
import com.mindspark.compose.features.notifications.logic.routeForActionUrl
import com.mindspark.compose.features.notifications.model.NotificationItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max

data class NotificationsUiState(
    val items: List<NotificationItem> = emptyList(),
    val unread: Int = 0,
    val loading: Boolean = false,
    val error: String? = null
)

class NotificationsViewModel(
    private val repository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private val _navigateTo = MutableStateFlow<String?>(null)
    val navigateTo: StateFlow<String?> = _navigateTo.asStateFlow()

    private var pollingJob: Job? = null

    fun refreshUnread() {
        viewModelScope.launch {
            try {
                val count = repository.unreadCount()
                _uiState.update { it.copy(unread = count) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing unread count on background refresh failure.
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val list = repository.list()
                _uiState.update {
                    it.copy(
                        items = list.items,
                        unread = list.unreadCount,
                        loading = false,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.message ?: "Failed to load notifications") }
            }
        }
    }

    fun markRead(id: String) {
        val prev = _uiState.value
        val target = prev.items.firstOrNull { it.id == id } ?: return
        if (target.isRead) return

        _uiState.update { state ->
            state.copy(
                items = state.items.map { if (it.id == id) it.copy(isRead = true) else it },
                unread = max(0, state.unread - 1)
            )
        }
        viewModelScope.launch {
            try {
                repository.markRead(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = prev
            }
        }
    }

    fun markAllRead() {
        val prev = _uiState.value
        if (prev.unread == 0 && prev.items.all { it.isRead }) return

        _uiState.update { state ->
            state.copy(
                items = state.items.map { it.copy(isRead = true) },
                unread = 0
            )
        }
        viewModelScope.launch {
            try {
                repository.markAllRead()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = prev
            }
        }
    }

    fun delete(id: String) {
        val prev = _uiState.value
        val target = prev.items.firstOrNull { it.id == id } ?: return
        val nextUnread = if (target.isRead) prev.unread else max(0, prev.unread - 1)

        _uiState.update { state ->
            state.copy(
                items = state.items.filterNot { it.id == id },
                unread = nextUnread
            )
        }
        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = prev
            }
        }
    }

    fun onItemClick(item: NotificationItem) {
        if (!item.isRead) {
            markRead(item.id)
        }
        val route = routeForActionUrl(item.actionUrl)
        if (route != null) {
            _navigateTo.value = route
        }
    }

    fun navigated() {
        _navigateTo.value = null
    }

    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (true) {
                try {
                    val count = repository.unreadCount()
                    _uiState.update { it.copy(unread = count) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Errors never stop the polling loop.
                }
                delay(30_000L)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun reset() {
        stopPolling()
        _uiState.value = NotificationsUiState()
        _navigateTo.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindSparkApplication
                return NotificationsViewModel(app.container.notificationRepository) as T
            }
        }
    }
}
