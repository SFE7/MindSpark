package com.mindspark.compose.features.ai.model

import kotlinx.serialization.Serializable

@Serializable
data class AiMeta(
    val model: String = "",
    val tier: String = "FREE",
)

@Serializable
data class AiResponse<T>(
    val result: T,
    val meta: AiMeta = AiMeta(),
)

@Serializable
data class AiUserResponse(
    val userId: String = "",
    val tier: String = "FREE",
)

@Serializable
data class AiUsageResponse(
    val tier: String = "FREE",
    val dailyLimit: Int = 5,
    val usedToday: Int = 0,
    val remainingToday: Int = 5,
    val resetsAtUtc: String = "",
)

data class AiIdeaCategory(
    val id: Long? = null,
    val title: String,
)

data class AiRoomIdea(
    val id: String,
    val title: String? = null,
    val description: String? = null,
    val text: String? = null,
    val voteCount: Int? = null,
    val category: AiIdeaCategory? = null,
)

@Serializable
data class GenerateIdeasRequest(
    val topic: String,
    val context: String? = null,
    val count: Int? = null,
)

@Serializable
data class GeneratedIdeaItem(
    val title: String,
    val description: String,
)

@Serializable
data class GenerateIdeasResult(
    val ideas: List<GeneratedIdeaItem> = emptyList(),
)

@Serializable
data class ImproveIdeaPayload(
    val id: String? = null,
    val text: String,
)

@Serializable
data class ImproveIdeaRequest(
    val idea: ImproveIdeaPayload,
    val mode: String,
)

@Serializable
data class ImproveIdeaResult(
    val title: String,
    val text: String,
    val changes: List<String> = emptyList(),
)

@Serializable
data class GroupIdeaItem(
    val id: String,
    val text: String,
)

@Serializable
data class GroupIdeasRequest(
    val ideas: List<GroupIdeaItem>,
)

@Serializable
data class GroupItem(
    val name: String,
    val ideaIds: List<String> = emptyList(),
    val rationale: String = "",
)

@Serializable
data class GroupIdeasResult(
    val groups: List<GroupItem> = emptyList(),
    val ungroupedIds: List<String> = emptyList(),
)

@Serializable
data class ActionPlanIdeaItem(
    val id: String,
    val text: String,
)

@Serializable
data class ActionPlanRequest(
    val goal: String? = null,
    val ideas: List<ActionPlanIdeaItem>,
)

@Serializable
data class PlanStep(
    val order: Int,
    val title: String,
    val description: String,
    val priority: String = "",
    val relatedIdeaIds: List<String> = emptyList(),
)

@Serializable
data class ActionPlanResult(
    val title: String,
    val steps: List<PlanStep> = emptyList(),
    val quickWins: List<String> = emptyList(),
)

@Serializable
data class FindRisksIdeaPayload(
    val id: String? = null,
    val text: String,
)

@Serializable
data class FindRisksRequest(
    val idea: FindRisksIdeaPayload,
    val context: String? = null,
)

@Serializable
data class RiskItem(
    val title: String,
    val description: String,
    val severity: String,
    val mitigation: String,
)

@Serializable
data class FindRisksResult(
    val risks: List<RiskItem> = emptyList(),
)

@Serializable
data class CompareIdeaItem(
    val id: String,
    val text: String,
)

@Serializable
data class CompareIdeasRequest(
    val ideas: List<CompareIdeaItem>,
)

@Serializable
data class ComparisonItem(
    val ideaId: String,
    val scores: Map<String, Int> = emptyMap(),
    val strengths: List<String> = emptyList(),
    val weaknesses: List<String> = emptyList(),
)

@Serializable
data class CompareRecommendation(
    val ideaId: String = "",
    val reason: String = "",
)

@Serializable
data class CompareIdeasResult(
    val criteria: List<String> = emptyList(),
    val comparison: List<ComparisonItem> = emptyList(),
    val recommendation: CompareRecommendation = CompareRecommendation(),
)

@Serializable
data class SessionIdeaItem(
    val id: String,
    val text: String,
    val votes: Int? = null,
    val category: String? = null,
)

@Serializable
data class SummarizeSessionRequest(
    val sessionTitle: String? = null,
    val ideas: List<SessionIdeaItem>,
)

@Serializable
data class TopIdeaItem(
    val id: String,
    val reason: String,
)

@Serializable
data class SummarizeSessionResult(
    val summary: String,
    val themes: List<String> = emptyList(),
    val topIdeas: List<TopIdeaItem> = emptyList(),
    val openQuestions: List<String> = emptyList(),
)
