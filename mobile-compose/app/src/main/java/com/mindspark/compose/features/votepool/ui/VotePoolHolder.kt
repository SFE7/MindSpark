package com.mindspark.compose.features.votepool.ui

import com.mindspark.compose.core.network.apiErrorBody
import com.mindspark.compose.core.network.apiErrorCode
import com.mindspark.compose.core.network.isRoomStateError
import com.mindspark.compose.features.votepool.data.VotePoolRepository
import com.mindspark.compose.features.votepool.logic.CastCheck
import com.mindspark.compose.features.votepool.logic.VotePoolRules
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.votepool.model.VotePoolStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class VotePoolHolder(
    private val roomId: String,
    private val scope: CoroutineScope,
    private val repo: VotePoolRepository,
    private val canEditProvider: () -> Boolean,
    private val isOwnerProvider: () -> Boolean,
    private val refreshRoom: suspend () -> Boolean
) {
    private val _active = MutableStateFlow<VotePool?>(null)
    val active: StateFlow<VotePool?> = _active.asStateFlow()

    private val _latestClosed = MutableStateFlow<VotePool?>(null)
    val latestClosed: StateFlow<VotePool?> = _latestClosed.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _resultsVisible = MutableStateFlow(false)
    val resultsVisible: StateFlow<Boolean> = _resultsVisible.asStateFlow()

    private var loadInFlight = false
    private var pendingReload = false

    fun clearError() {
        _error.value = null
    }

    fun showResults() {
        _resultsVisible.value = true
    }

    fun dismissResults() {
        _resultsVisible.value = false
    }

    fun onPoolEvent() {
        load()
    }

    fun load() {
        if (loadInFlight) {
            pendingReload = true
            return
        }
        loadInFlight = true
        scope.launch {
            try {
                do {
                    pendingReload = false
                    try {
                        val pool = repo.active(roomId, includeLatestClosed = true)
                        applyLoadedPool(pool)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Keep current state on background poll/resync failure
                    }
                } while (pendingReload)
            } finally {
                loadInFlight = false
            }
        }
    }

    private fun applyLoadedPool(pool: VotePool?) {
        when {
            pool == null -> {
                _active.value = null
                _latestClosed.value = null
            }
            pool.poolStatus == VotePoolStatus.OPEN -> {
                _active.value = pool
            }
            else -> {
                _active.value = null
                _latestClosed.value = pool
            }
        }
    }

    fun start(title: String, votes: Int = 3, allowMultiple: Boolean = true) {
        if (!canEditProvider() || !isOwnerProvider()) return
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            _error.value = "Pool title is required."
            return
        }
        val clamped = VotePoolRules.clampVotes(votes)
        _busy.value = true
        _error.value = null
        scope.launch {
            try {
                val created = repo.create(roomId, trimmed, clamped, allowMultiple)
                applyLoadedPool(created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                handleMutationError(e)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _busy.value = false
            }
        }
    }

    fun cast(ideaId: String) {
        if (!canEditProvider()) return
        val pool = _active.value ?: return
        when (val check = VotePoolRules.canCast(pool, ideaId, canEdit = true)) {
            is CastCheck.NoVotesLeft -> {
                _error.value = check.message
                return
            }
            is CastCheck.OnlyOnePerIdea -> {
                _error.value = check.message
                return
            }
            CastCheck.Locked -> return
            CastCheck.Allowed -> Unit
        }
        _busy.value = true
        _error.value = null
        scope.launch {
            try {
                val updated = repo.cast(roomId, pool.id, ideaId)
                applyLoadedPool(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                handleMutationError(e)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _busy.value = false
            }
        }
    }

    fun remove(ideaId: String) {
        if (!canEditProvider()) return
        val pool = _active.value ?: return
        if ((pool.myVotesByIdeaId[ideaId] ?: 0) <= 0) return
        _busy.value = true
        _error.value = null
        scope.launch {
            try {
                val updated = repo.remove(roomId, pool.id, ideaId)
                applyLoadedPool(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                handleMutationError(e)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _busy.value = false
            }
        }
    }

    fun end() {
        if (!canEditProvider() || !isOwnerProvider()) return
        val pool = _active.value ?: return
        _busy.value = true
        _error.value = null
        scope.launch {
            try {
                val closed = repo.close(roomId, pool.id)
                applyLoadedPool(closed)
                _resultsVisible.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                handleMutationError(e)
            } catch (_: IOException) {
                _error.value = "Network error. Please try again."
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun handleMutationError(e: HttpException) {
        val code = apiErrorCode(e)
        when {
            code == "VOTE_BUDGET_EXCEEDED" -> {
                _error.value = "You have used all your pool votes."
                load()
            }
            code == "ACTIVE_VOTE_POOL_EXISTS" -> {
                _error.value = "An active vote pool already exists."
                load()
            }
            isRoomStateError(e) -> {
                if (!refreshRoom()) return
                _error.value = "The vote pool changed, so it was reloaded."
                load()
            }
            e.code() == 404 -> {
                load()
            }
            else -> {
                _error.value = apiErrorBody(e)?.message ?: "Vote pool action failed."
            }
        }
    }
}
