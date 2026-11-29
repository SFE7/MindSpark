package com.mindspark.compose.features.ai

import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.AuthTokens
import com.mindspark.compose.core.auth.InMemoryTokenStore
import com.mindspark.compose.core.network.buildLongTimeoutClient
import com.mindspark.compose.core.network.buildOkHttp
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.mindspark.compose.features.ai.data.AiApi
import com.mindspark.compose.features.ai.data.NetworkAiRepository
import com.mindspark.compose.features.ai.model.ActionPlanIdeaItem
import com.mindspark.compose.features.ai.model.ActionPlanRequest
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
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class AiRepositoryTest {

    private val server = MockWebServer()
    private lateinit var repo: NetworkAiRepository

    @Before
    fun setUp() {
        server.start()
        val auth = AuthService(
            object : AuthGateway {
                override fun refresh(refreshToken: String): AuthTokens =
                    AuthTokens("a2", "r2", "i2", Long.MAX_VALUE)
                override fun logout(refreshToken: String) {}
            },
            InMemoryTokenStore()
        )
        auth.saveLogin(AuthTokens("token-1", "r1", "i1", Long.MAX_VALUE))
        val client = buildLongTimeoutClient(buildOkHttp(auth), 15)
        val json = Json { ignoreUnknownKeys = true }
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AiApi::class.java)
        repo = NetworkAiRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun callsAllNineEndpointsWithExpectedPathsAndBodies() = runTest {
        server.enqueue(MockResponse().setBody("""{"userId":"u1","tier":"FREE"}"""))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_usage.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_generate_ideas.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_improve.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_group.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_action_plan.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_risks.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_compare.json")))
        server.enqueue(MockResponse().setBody(fixture("v2/ai_summarize.json")))

        val me = repo.me()
        assertEquals("FREE", me.tier)
        assertEquals("/api/ai/me", server.takeRequest().path)

        val usage = repo.usage()
        assertEquals(4, usage.remainingToday)
        assertEquals("/api/ai/usage", server.takeRequest().path)

        val gen = repo.generateIdeas(GenerateIdeasRequest("CI", "mobile", 3))
        assertEquals("Offline Queue", gen.result.ideas.first().title)
        val genReq = server.takeRequest()
        assertEquals("/api/ai/ideas/generate", genReq.path)
        assertTrue(genReq.body.readUtf8().contains(""""topic":"CI""""))

        val imp = repo.improveIdea(ImproveIdeaRequest(ImproveIdeaPayload("i1", "CI"), "improve"))
        assertEquals("Automate CI checks", imp.result.title)
        val impReq = server.takeRequest()
        assertEquals("/api/ai/ideas/improve", impReq.path)
        assertTrue(impReq.body.readUtf8().contains(""""mode":"improve""""))

        val grp = repo.groupIdeas(GroupIdeasRequest(listOf(GroupIdeaItem("1", "a"), GroupIdeaItem("2", "b"))))
        assertEquals("DevOps", grp.result.groups.first().name)
        assertEquals("/api/ai/ideas/group", server.takeRequest().path)

        val plan = repo.actionPlan(ActionPlanRequest("ship", listOf(ActionPlanIdeaItem("1", "a"))))
        assertEquals("CI Rollout Plan", plan.result.title)
        assertEquals("/api/ai/ideas/action-plan", server.takeRequest().path)

        val risks = repo.findRisks(FindRisksRequest(FindRisksIdeaPayload("1", "a"), "prod"))
        assertEquals("Flaky tests", risks.result.risks.first().title)
        assertEquals("/api/ai/ideas/risks", server.takeRequest().path)

        val cmp = repo.compareIdeas(CompareIdeasRequest(listOf(CompareIdeaItem("1", "a"), CompareIdeaItem("2", "b"))))
        assertEquals(2, cmp.result.criteria.size)
        assertEquals("/api/ai/ideas/compare", server.takeRequest().path)

        val sum = repo.summarizeSession(SummarizeSessionRequest("Retro", listOf(SessionIdeaItem("1", "a", 3, "Tech"))))
        assertEquals("Team aligned on automating CI.", sum.result.summary)
        assertEquals("/api/ai/sessions/summarize", server.takeRequest().path)
    }

    @Test
    fun delayed12SecondResponseSucceedsWith15SecondAiClient() = runTest {
        server.enqueue(
            MockResponse()
                .setBody(fixture("v2/ai_generate_ideas.json"))
                .setBodyDelay(12, TimeUnit.SECONDS)
        )

        val res = repo.generateIdeas(GenerateIdeasRequest("Slow topic"))
        assertEquals("Offline Queue", res.result.ideas.first().title)
    }

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("fixtures/$name")!!.readText()
}
