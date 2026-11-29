package com.mindspark.compose.features.ai.logic

import com.mindspark.compose.features.ai.model.ActionPlanIdeaItem
import com.mindspark.compose.features.ai.model.ActionPlanRequest
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.CompareIdeaItem
import com.mindspark.compose.features.ai.model.CompareIdeasRequest
import com.mindspark.compose.features.ai.model.FindRisksIdeaPayload
import com.mindspark.compose.features.ai.model.FindRisksRequest
import com.mindspark.compose.features.ai.model.GenerateIdeasRequest
import com.mindspark.compose.features.ai.model.GroupIdeaItem
import com.mindspark.compose.features.ai.model.GroupIdeasRequest
import com.mindspark.compose.features.ai.model.ImproveIdeaPayload
import com.mindspark.compose.features.ai.model.ImproveIdeaRequest
import com.mindspark.compose.features.ai.model.SessionIdeaItem
import com.mindspark.compose.features.ai.model.SummarizeSessionRequest

sealed interface AiPayloadResult<out T> {
    data class Valid<T>(val request: T) : AiPayloadResult<T>
    data class Invalid(val message: String) : AiPayloadResult<Nothing>
}

fun clampIdeaText(title: String, description: String): Pair<String, String> =
    title.take(AiCaps.IDEA_TITLE_BACKEND_MAX) to description.take(AiCaps.IDEA_DESCRIPTION_BACKEND_MAX)

fun ideaText(idea: AiRoomIdea): String {
    val main = (idea.title?.takeIf { it.isNotBlank() } ?: idea.text ?: "").trim()
    val desc = (idea.description ?: "").trim()
    if (main.isNotEmpty() && desc.isNotEmpty()) return "$main: $desc"
    return main.ifEmpty { desc }.ifEmpty { "Untitled" }
}

fun buildGenerateRequest(
    topic: String,
    context: String? = null,
    count: Int = AiCaps.GENERATE_DEFAULT_COUNT,
): AiPayloadResult<GenerateIdeasRequest> {
    val trimmed = topic.trim()
    if (trimmed.isEmpty()) return AiPayloadResult.Invalid("Topic is required.")
    if (trimmed.length > AiCaps.MAX_TOPIC_CHARS) {
        return AiPayloadResult.Invalid("Topic must be at most ${AiCaps.MAX_TOPIC_CHARS} characters.")
    }
    return AiPayloadResult.Valid(
        GenerateIdeasRequest(
            topic = trimmed,
            context = context?.trim()?.takeIf { it.isNotEmpty() },
            count = count.coerceIn(AiCaps.GENERATE_MIN_COUNT, AiCaps.GENERATE_MAX_COUNT),
        )
    )
}

fun buildGroupRequest(ideas: List<AiRoomIdea>): AiPayloadResult<GroupIdeasRequest> {
    if (ideas.size < AiCaps.GROUP_MIN_IDEAS) {
        return AiPayloadResult.Invalid("At least 2 ideas on the canvas are required to identify thematic groups.")
    }
    val payload = ideas.take(AiCaps.GROUP_MAX_IDEAS).map { GroupIdeaItem(it.id, ideaText(it)) }
    return AiPayloadResult.Valid(GroupIdeasRequest(payload))
}

fun buildSummarizeRequest(
    sessionTitle: String?,
    ideas: List<AiRoomIdea>,
): AiPayloadResult<SummarizeSessionRequest> {
    if (ideas.size < AiCaps.SUMMARIZE_MIN_IDEAS) {
        return AiPayloadResult.Invalid("Add ideas to the canvas before generating a session summary.")
    }
    val payload = ideas.take(AiCaps.SUMMARIZE_MAX_IDEAS).map {
        SessionIdeaItem(
            id = it.id,
            text = ideaText(it),
            votes = it.voteCount,
            category = it.category?.title,
        )
    }
    return AiPayloadResult.Valid(
        SummarizeSessionRequest(
            sessionTitle = sessionTitle?.trim()?.takeIf { it.isNotEmpty() },
            ideas = payload,
        )
    )
}

fun buildCompareRequest(
    ideas: List<AiRoomIdea>,
    selectedIds: List<String>,
): AiPayloadResult<CompareIdeasRequest> {
    val selected = ideas.filter { it.id in selectedIds }
    if (selected.size < AiCaps.COMPARE_MIN_IDEAS || selected.size > AiCaps.COMPARE_MAX_IDEAS) {
        return AiPayloadResult.Invalid("Select 2 to 4 ideas to compare.")
    }
    return AiPayloadResult.Valid(CompareIdeasRequest(selected.map { CompareIdeaItem(it.id, ideaText(it)) }))
}

fun buildActionPlanRequest(
    idea: AiRoomIdea?,
    goal: String? = null,
): AiPayloadResult<ActionPlanRequest> {
    if (idea == null) return AiPayloadResult.Invalid("Select an idea first.")
    return AiPayloadResult.Valid(
        ActionPlanRequest(
            goal = goal?.trim()?.takeIf { it.isNotEmpty() },
            ideas = listOf(ActionPlanIdeaItem(idea.id, ideaText(idea))),
        )
    )
}

fun buildRisksRequest(
    idea: AiRoomIdea?,
    context: String? = null,
): AiPayloadResult<FindRisksRequest> {
    if (idea == null) return AiPayloadResult.Invalid("Select an idea first.")
    return AiPayloadResult.Valid(
        FindRisksRequest(
            idea = FindRisksIdeaPayload(idea.id, ideaText(idea)),
            context = context?.trim()?.takeIf { it.isNotEmpty() },
        )
    )
}

fun buildImproveRequest(
    idea: AiRoomIdea?,
    mode: String,
): AiPayloadResult<ImproveIdeaRequest> {
    if (idea == null) return AiPayloadResult.Invalid("Select an idea first.")
    val normalizedMode = if (mode == "expand") "expand" else "improve"
    return AiPayloadResult.Valid(
        ImproveIdeaRequest(
            idea = ImproveIdeaPayload(idea.id, ideaText(idea)),
            mode = normalizedMode,
        )
    )
}
