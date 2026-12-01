package com.mindspark.compose.features.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mindspark.compose.MindSparkApplication
import com.mindspark.compose.features.ai.data.AiRepository
import com.mindspark.compose.features.ai.logic.AiCaps
import com.mindspark.compose.features.ai.logic.AiErrorCode
import com.mindspark.compose.features.ai.logic.AiPayloadResult
import com.mindspark.compose.features.ai.logic.NormalizedAiError
import com.mindspark.compose.features.ai.logic.buildActionPlanRequest
import com.mindspark.compose.features.ai.logic.buildCompareRequest
import com.mindspark.compose.features.ai.logic.buildGenerateRequest
import com.mindspark.compose.features.ai.logic.buildGroupRequest
import com.mindspark.compose.features.ai.logic.buildImproveRequest
import com.mindspark.compose.features.ai.logic.buildRisksRequest
import com.mindspark.compose.features.ai.logic.buildSummarizeRequest
import com.mindspark.compose.features.ai.logic.clampIdeaText
import com.mindspark.compose.features.ai.logic.normalizeAiError
import com.mindspark.compose.features.ai.model.ActionPlanResult
import com.mindspark.compose.features.ai.model.AiResponse
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.features.ai.model.CompareIdeasResult
import com.mindspark.compose.features.ai.model.FindRisksResult
import com.mindspark.compose.features.ai.model.GenerateIdeasResult
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.features.ai.model.GroupIdeasResult
import com.mindspark.compose.features.ai.model.ImproveIdeaResult
import com.mindspark.compose.features.ai.model.SummarizeSessionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AiMode { Room, Idea }
enum class RoomAiTool { Generate, Group, Summarize, Compare }
enum class IdeaAiTool { Improve, ActionPlan, Risks }

data class AiUiState(
    val mode: AiMode = AiMode.Room,
    val roomTool: RoomAiTool = RoomAiTool.Generate,
    val ideaTool: IdeaAiTool = IdeaAiTool.Improve,
    val generateResult: AiResponse<GenerateIdeasResult>? = null,
    val groupResult: AiResponse<GroupIdeasResult>? = null,
    val summarizeResult: AiResponse<SummarizeSessionResult>? = null,
    val compareResult: AiResponse<CompareIdeasResult>? = null,
    val improveResult: AiResponse<ImproveIdeaResult>? = null,
    val actionPlanResult: AiResponse<ActionPlanResult>? = null,
    val risksResult: AiResponse<FindRisksResult>? = null,
    val loading: Boolean = false,
    val error: NormalizedAiError? = null,
    val tier: String? = null,
    val usage: AiUsageResponse? = null,
    val retrySeconds: Int = 0,
    val copied: String? = null,
    val added: Set<String> = emptySet(),
    val improveApplied: Boolean = false,
    val improveAddedAsNew: Boolean = false,
    val selectedIdeaId: String? = null,
    val compareSelected: List<String> = emptyList(),
)

class AiViewModel(
    private val roomId: String,
    private val repo: AiRepository,
    private val ideasProvider: () -> List<AiRoomIdea>,
    private val canEditProvider: () -> Boolean,
    private val onAddIdea: (title: String, description: String) -> Unit,
    private val onUpdateIdea: (id: String, title: String, text: String) -> Unit,
) : ViewModel() {

    private val _state = MutableStateFlow(AiUiState())
    val state: StateFlow<AiUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var lastAction: (() -> Unit)? = null

    val activeSummaryText: String?
        get() {
            val s = _state.value
            val summary = s.summarizeResult?.result?.summary
            if (!summary.isNullOrBlank()) return summary
            val plan = s.actionPlanResult?.result ?: return null
            val stepsText = plan.steps.joinToString("\n") { "${it.order}. ${it.title}: ${it.description}" }
            return "${plan.title}\n\n$stepsText"
        }

    fun open(selectedIdea: String? = null) {
        val validIds = ideasProvider().map { it.id }.toSet()
        _state.update { curr ->
            val ideaChanged = selectedIdea != null && selectedIdea != curr.selectedIdeaId
            val base = if (ideaChanged) clearIdeaResults(curr) else curr
            base.copy(
                selectedIdeaId = selectedIdea ?: curr.selectedIdeaId,
                mode = if (selectedIdea != null) AiMode.Idea else AiMode.Room,
                compareSelected = curr.compareSelected.filter { it in validIds },
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                coroutineScope {
                    val userDeferred = async { repo.me() }
                    val usageDeferred = async { repo.usage() }
                    val user = userDeferred.await()
                    val usage = usageDeferred.await()
                    _state.update {
                        it.copy(
                            tier = user.tier.ifBlank { usage.tier },
                            usage = usage,
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(error = normalizeAiError(e)) }
            }
        }
    }

    fun syncIdeas(ideas: List<AiRoomIdea>) {
        val validIds = ideas.map { it.id }.toSet()
        _state.update { curr ->
            val filtered = curr.compareSelected.filter { it in validIds }
            if (filtered.size == curr.compareSelected.size) curr else curr.copy(compareSelected = filtered)
        }
    }

    fun setMode(mode: AiMode) {
        _state.update { it.copy(mode = mode, error = null) }
    }

    fun setRoomTool(tool: RoomAiTool) {
        _state.update { it.copy(roomTool = tool, error = null) }
    }

    fun setIdeaTool(tool: IdeaAiTool) {
        _state.update { it.copy(ideaTool = tool, error = null) }
    }

    fun selectIdea(id: String?) {
        _state.update { curr ->
            val base = if (id != curr.selectedIdeaId) clearIdeaResults(curr) else curr
            base.copy(selectedIdeaId = id, error = null)
        }
    }

    private fun clearIdeaResults(s: AiUiState): AiUiState = s.copy(
        improveResult = null,
        actionPlanResult = null,
        risksResult = null,
        improveApplied = false,
        improveAddedAsNew = false,
    )

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun toggleCompare(id: String) {
        val validIds = ideasProvider().map { it.id }.toSet()
        _state.update { curr ->
            val pruned = curr.compareSelected.filter { it in validIds }
            val next = if (id in pruned) {
                pruned.filterNot { it == id }
            } else if (pruned.size < AiCaps.COMPARE_MAX_IDEAS) {
                pruned + id
            } else {
                pruned
            }
            curr.copy(compareSelected = next)
        }
    }

    fun generate(topic: String, context: String? = null, count: Int = AiCaps.GENERATE_DEFAULT_COUNT) {
        if (topic.isBlank() || _state.value.loading) return
        lastAction = { generate(topic, context, count) }
        val built = buildGenerateRequest(topic, context, count)
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(generateResult = null) }) {
            val res = repo.generateIdeas(req)
            _state.update { it.copy(generateResult = res) }
        }
    }

    fun group() {
        if (_state.value.loading) return
        lastAction = { group() }
        val built = buildGroupRequest(ideasProvider())
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(groupResult = null) }) {
            val res = repo.groupIdeas(req)
            _state.update { it.copy(groupResult = res) }
        }
    }

    fun summarize(sessionTitle: String? = null) {
        if (_state.value.loading) return
        lastAction = { summarize(sessionTitle) }
        val built = buildSummarizeRequest(sessionTitle, ideasProvider())
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(summarizeResult = null) }) {
            val res = repo.summarizeSession(req)
            _state.update { it.copy(summarizeResult = res) }
        }
    }

    fun compare() {
        if (_state.value.loading) return
        lastAction = { compare() }
        val built = buildCompareRequest(ideasProvider(), _state.value.compareSelected)
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(compareResult = null) }) {
            val res = repo.compareIdeas(req)
            _state.update { it.copy(compareResult = res) }
        }
    }

    fun improve(mode: String = "improve") {
        if (_state.value.loading) return
        lastAction = { improve(mode) }
        val idea = currentIdea()
        val built = buildImproveRequest(idea, mode)
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(improveResult = null, improveApplied = false, improveAddedAsNew = false) }) {
            val res = repo.improveIdea(req)
            _state.update { it.copy(improveResult = res) }
        }
    }

    fun actionPlan(goal: String? = null) {
        if (_state.value.loading) return
        lastAction = { actionPlan(goal) }
        val built = buildActionPlanRequest(currentIdea(), goal)
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(actionPlanResult = null) }) {
            val res = repo.actionPlan(req)
            _state.update { it.copy(actionPlanResult = res) }
        }
    }

    fun risks(context: String? = null) {
        if (_state.value.loading) return
        lastAction = { risks(context) }
        val built = buildRisksRequest(currentIdea(), context)
        if (built is AiPayloadResult.Invalid) {
            _state.update { it.copy(error = NormalizedAiError(AiErrorCode.VALIDATION_ERROR, built.message, canRetry = false)) }
            return
        }
        val req = (built as AiPayloadResult.Valid).request
        runTool(clearPrevious = { it.copy(risksResult = null) }) {
            val res = repo.findRisks(req)
            _state.update { it.copy(risksResult = res) }
        }
    }

    fun retry() {
        val s = _state.value
        if (s.loading || s.retrySeconds > 0 || s.error?.canRetry == false) return
        clearError()
        lastAction?.invoke()
    }

    fun addGenerated(item: GeneratedIdeaItem) {
        if (!canEditProvider()) return
        if (item.title in _state.value.added) return
        val (clampedTitle, clampedDesc) = clampIdeaText(item.title, item.description)
        onAddIdea(clampedTitle, clampedDesc)
        _state.update { it.copy(added = it.added + item.title) }
    }

    fun applyImproved() {
        if (!canEditProvider() || _state.value.improveApplied) return
        val ideaId = _state.value.selectedIdeaId ?: return
        val res = _state.value.improveResult?.result ?: return
        val (clampedTitle, clampedText) = clampIdeaText(res.title, res.text)
        onUpdateIdea(ideaId, clampedTitle, clampedText)
        _state.update { it.copy(improveApplied = true) }
    }

    fun addImprovedAsNew() {
        if (!canEditProvider() || _state.value.improveAddedAsNew) return
        val res = _state.value.improveResult?.result ?: return
        val (clampedTitle, clampedText) = clampIdeaText(res.title, res.text)
        onAddIdea(clampedTitle, clampedText)
        _state.update { it.copy(improveAddedAsNew = true) }
    }

    private fun currentIdea(): AiRoomIdea? {
        val id = _state.value.selectedIdeaId ?: return null
        return ideasProvider().find { it.id == id }
    }

    private fun runTool(
        clearPrevious: (AiUiState) -> AiUiState,
        block: suspend () -> Unit,
    ) {
        stopCountdown()
        _state.update { clearPrevious(it).copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val normalized = normalizeAiError(e)
                _state.update { it.copy(error = normalized) }
                if (normalized.code == AiErrorCode.PROVIDER_BUSY) {
                    startCountdown(normalized.retryAfterSeconds ?: 60)
                }
            } finally {
                _state.update { it.copy(loading = false) }
                refreshUsageSilently()
            }
        }
    }

    private suspend fun refreshUsageSilently() {
        try {
            val usage = repo.usage()
            _state.update {
                it.copy(
                    usage = usage,
                    tier = usage.tier.ifBlank { it.tier },
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    private fun startCountdown(seconds: Int) {
        stopCountdown()
        if (seconds <= 0) return
        _state.update { it.copy(retrySeconds = seconds) }
        countdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(retrySeconds = remaining) }
            }
        }
    }

    private fun stopCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _state.update { it.copy(retrySeconds = 0) }
    }

    override fun onCleared() {
        stopCountdown()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            roomId: String,
            ideasProvider: () -> List<AiRoomIdea>,
            canEditProvider: () -> Boolean,
            onAddIdea: (title: String, description: String) -> Unit,
            onUpdateIdea: (id: String, title: String, text: String) -> Unit,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindSparkApplication
                AiViewModel(
                    roomId = roomId,
                    repo = app.container.aiRepository,
                    ideasProvider = ideasProvider,
                    canEditProvider = canEditProvider,
                    onAddIdea = onAddIdea,
                    onUpdateIdea = onUpdateIdea,
                )
            }
        }
    }
}
