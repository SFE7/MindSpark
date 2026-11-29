package com.mindspark.compose.features.ai.data

import com.mindspark.compose.features.ai.model.ActionPlanRequest
import com.mindspark.compose.features.ai.model.ActionPlanResult
import com.mindspark.compose.features.ai.model.AiResponse
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.features.ai.model.AiUserResponse
import com.mindspark.compose.features.ai.model.CompareIdeasRequest
import com.mindspark.compose.features.ai.model.CompareIdeasResult
import com.mindspark.compose.features.ai.model.FindRisksRequest
import com.mindspark.compose.features.ai.model.FindRisksResult
import com.mindspark.compose.features.ai.model.GenerateIdeasRequest
import com.mindspark.compose.features.ai.model.GenerateIdeasResult
import com.mindspark.compose.features.ai.model.GroupIdeasRequest
import com.mindspark.compose.features.ai.model.GroupIdeasResult
import com.mindspark.compose.features.ai.model.ImproveIdeaRequest
import com.mindspark.compose.features.ai.model.ImproveIdeaResult
import com.mindspark.compose.features.ai.model.SummarizeSessionRequest
import com.mindspark.compose.features.ai.model.SummarizeSessionResult

interface AiRepository {
    suspend fun me(): AiUserResponse
    suspend fun usage(): AiUsageResponse
    suspend fun generateIdeas(request: GenerateIdeasRequest): AiResponse<GenerateIdeasResult>
    suspend fun improveIdea(request: ImproveIdeaRequest): AiResponse<ImproveIdeaResult>
    suspend fun groupIdeas(request: GroupIdeasRequest): AiResponse<GroupIdeasResult>
    suspend fun actionPlan(request: ActionPlanRequest): AiResponse<ActionPlanResult>
    suspend fun findRisks(request: FindRisksRequest): AiResponse<FindRisksResult>
    suspend fun compareIdeas(request: CompareIdeasRequest): AiResponse<CompareIdeasResult>
    suspend fun summarizeSession(request: SummarizeSessionRequest): AiResponse<SummarizeSessionResult>
}

class NetworkAiRepository(private val api: AiApi) : AiRepository {
    override suspend fun me(): AiUserResponse = api.me()
    override suspend fun usage(): AiUsageResponse = api.usage()
    override suspend fun generateIdeas(request: GenerateIdeasRequest) = api.generateIdeas(request)
    override suspend fun improveIdea(request: ImproveIdeaRequest) = api.improveIdea(request)
    override suspend fun groupIdeas(request: GroupIdeasRequest) = api.groupIdeas(request)
    override suspend fun actionPlan(request: ActionPlanRequest) = api.actionPlan(request)
    override suspend fun findRisks(request: FindRisksRequest) = api.findRisks(request)
    override suspend fun compareIdeas(request: CompareIdeasRequest) = api.compareIdeas(request)
    override suspend fun summarizeSession(request: SummarizeSessionRequest) = api.summarizeSession(request)
}
