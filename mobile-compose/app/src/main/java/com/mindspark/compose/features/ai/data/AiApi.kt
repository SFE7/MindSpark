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
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AiApi {
    @GET("api/ai/me")
    suspend fun me(): AiUserResponse

    @GET("api/ai/usage")
    suspend fun usage(): AiUsageResponse

    @POST("api/ai/ideas/generate")
    suspend fun generateIdeas(@Body request: GenerateIdeasRequest): AiResponse<GenerateIdeasResult>

    @POST("api/ai/ideas/improve")
    suspend fun improveIdea(@Body request: ImproveIdeaRequest): AiResponse<ImproveIdeaResult>

    @POST("api/ai/ideas/group")
    suspend fun groupIdeas(@Body request: GroupIdeasRequest): AiResponse<GroupIdeasResult>

    @POST("api/ai/ideas/action-plan")
    suspend fun actionPlan(@Body request: ActionPlanRequest): AiResponse<ActionPlanResult>

    @POST("api/ai/ideas/risks")
    suspend fun findRisks(@Body request: FindRisksRequest): AiResponse<FindRisksResult>

    @POST("api/ai/ideas/compare")
    suspend fun compareIdeas(@Body request: CompareIdeasRequest): AiResponse<CompareIdeasResult>

    @POST("api/ai/sessions/summarize")
    suspend fun summarizeSession(@Body request: SummarizeSessionRequest): AiResponse<SummarizeSessionResult>
}
