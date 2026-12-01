package com.mindspark.compose.features.ai

import com.mindspark.compose.features.ai.data.AiRepository
import com.mindspark.compose.features.ai.logic.AiErrorCode
import com.mindspark.compose.features.ai.model.ActionPlanRequest
import com.mindspark.compose.features.ai.model.ActionPlanResult
import com.mindspark.compose.features.ai.model.AiMeta
import com.mindspark.compose.features.ai.model.AiResponse
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.features.ai.model.AiUserResponse
import com.mindspark.compose.features.ai.model.CompareIdeasRequest
import com.mindspark.compose.features.ai.model.CompareIdeasResult
import com.mindspark.compose.features.ai.model.CompareRecommendation
import com.mindspark.compose.features.ai.model.FindRisksRequest
import com.mindspark.compose.features.ai.model.FindRisksResult
import com.mindspark.compose.features.ai.model.GenerateIdeasRequest
import com.mindspark.compose.features.ai.model.GenerateIdeasResult
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.features.ai.model.GroupIdeasRequest
import com.mindspark.compose.features.ai.model.GroupIdeasResult
import com.mindspark.compose.features.ai.model.ImproveIdeaRequest
import com.mindspark.compose.features.ai.model.ImproveIdeaResult
import com.mindspark.compose.features.ai.model.PlanStep
import com.mindspark.compose.features.ai.model.SummarizeSessionRequest
import com.mindspark.compose.features.ai.model.SummarizeSessionResult
import com.mindspark.compose.features.ai.ui.AiMode
import com.mindspark.compose.features.ai.ui.AiViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AiViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAiRepository : AiRepository {
        var meCalls = 0
        var usageCalls = 0
        var generateCalls = 0
        var generateHandler: suspend (GenerateIdeasRequest) -> AiResponse<GenerateIdeasResult> = {
            AiResponse(
                GenerateIdeasResult(listOf(GeneratedIdeaItem("Idea 1", "Desc 1"))),
                AiMeta("gemini-2.5-flash", "FREE")
            )
        }
        var actionPlanHandler: suspend (ActionPlanRequest) -> AiResponse<ActionPlanResult> = {
            AiResponse(
                ActionPlanResult("Plan", listOf(PlanStep(1, "Step 1", "Do it", "high")), emptyList()),
                AiMeta("gemini-2.5-flash", "FREE")
            )
        }
        var summarizeHandler: suspend (SummarizeSessionRequest) -> AiResponse<SummarizeSessionResult> = {
            AiResponse(
                SummarizeSessionResult("Session summary"),
                AiMeta("gemini-2.5-flash", "FREE")
            )
        }

        override suspend fun me(): AiUserResponse {
            meCalls++
            return AiUserResponse("u1", "FREE")
        }

        override suspend fun usage(): AiUsageResponse {
            usageCalls++
            return AiUsageResponse("FREE", 5, usageCalls, 5 - usageCalls, "2026-11-30T00:00:00Z")
        }

        override suspend fun generateIdeas(request: GenerateIdeasRequest): AiResponse<GenerateIdeasResult> {
            generateCalls++
            return generateHandler(request)
        }

        override suspend fun improveIdea(request: ImproveIdeaRequest): AiResponse<ImproveIdeaResult> =
            AiResponse(ImproveIdeaResult("Improved", "Better text", listOf("Clearer")), AiMeta("m", "FREE"))

        override suspend fun groupIdeas(request: GroupIdeasRequest): AiResponse<GroupIdeasResult> =
            AiResponse(GroupIdeasResult(emptyList(), emptyList()), AiMeta("m", "FREE"))

        override suspend fun actionPlan(request: ActionPlanRequest): AiResponse<ActionPlanResult> =
            actionPlanHandler(request)

        override suspend fun findRisks(request: FindRisksRequest): AiResponse<FindRisksResult> =
            AiResponse(FindRisksResult(emptyList()), AiMeta("m", "FREE"))

        override suspend fun compareIdeas(request: CompareIdeasRequest): AiResponse<CompareIdeasResult> =
            AiResponse(CompareIdeasResult(emptyList(), emptyList(), CompareRecommendation("", "")), AiMeta("m", "FREE"))

        override suspend fun summarizeSession(request: SummarizeSessionRequest): AiResponse<SummarizeSessionResult> =
            summarizeHandler(request)
    }

    private fun buildVm(
        repo: FakeAiRepository = FakeAiRepository(),
        ideas: List<AiRoomIdea> = listOf(AiRoomIdea("i1", title = "One"), AiRoomIdea("i2", title = "Two")),
        canEdit: Boolean = true,
        addedOut: MutableList<Pair<String, String>> = mutableListOf(),
        updatedOut: MutableList<Triple<String, String, String>> = mutableListOf(),
    ) = AiViewModel(
        roomId = "room-1",
        repo = repo,
        ideasProvider = { ideas },
        canEditProvider = { canEdit },
        onAddIdea = { t, d -> addedOut.add(t to d) },
        onUpdateIdea = { id, t, txt -> updatedOut.add(Triple(id, t, txt)) }
    )

    @Test
    fun openReloadsMeAndUsageEveryTimeAndSwitchesModeForIdea() = runTest {
        val repo = FakeAiRepository()
        val vm = buildVm(repo)
        vm.open(null)
        advanceUntilIdle()
        assertEquals(1, repo.meCalls)
        assertEquals(1, repo.usageCalls)
        assertEquals(AiMode.Room, vm.state.value.mode)

        vm.open("i1")
        advanceUntilIdle()
        assertEquals(2, repo.meCalls)
        assertEquals(2, repo.usageCalls)
        assertEquals(AiMode.Idea, vm.state.value.mode)
        assertEquals("i1", vm.state.value.selectedIdeaId)
    }

    @Test
    fun blankTopicIgnoredAndGroupWithOneIdeaShowsValidationWithoutNetworkCall() = runTest {
        val repo = FakeAiRepository()
        val vm = buildVm(repo, ideas = listOf(AiRoomIdea("i1", title = "Only one")))
        vm.generate("   ")
        advanceUntilIdle()
        assertEquals(0, repo.generateCalls)

        vm.group()
        advanceUntilIdle()
        assertEquals(AiErrorCode.VALIDATION_ERROR, vm.state.value.error?.code)
        assertEquals(0, repo.usageCalls)
    }

    @Test
    fun compareSelectionCappedAtFour() {
        val ideas = (1..5).map { AiRoomIdea("i$it", title = "Idea $it") }
        val vm = buildVm(ideas = ideas)
        (1..5).forEach { vm.toggleCompare("i$it") }
        assertEquals(listOf("i1", "i2", "i3", "i4"), vm.state.value.compareSelected)
        vm.toggleCompare("i2")
        assertEquals(listOf("i1", "i3", "i4"), vm.state.value.compareSelected)
    }

    @Test
    fun providerBusyStartsCountdownAndBlocksRetryUntilZero() = runTest {
        val repo = FakeAiRepository()
        var attempt = 0
        repo.generateHandler = {
            attempt++
            if (attempt == 1) {
                throw HttpException(
                    Response.error<Any>(
                        429,
                        """{"error":"PROVIDER_BUSY","message":"Busy","retryAfterSeconds":3}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                )
            }
            AiResponse(GenerateIdeasResult(listOf(GeneratedIdeaItem("Recovered", "Ok"))), AiMeta("m", "FREE"))
        }

        val vm = buildVm(repo)
        vm.generate("CI")
        runCurrent()
        assertEquals(AiErrorCode.PROVIDER_BUSY, vm.state.value.error?.code)
        assertEquals(3, vm.state.value.retrySeconds)
        assertEquals(1, repo.usageCalls)

        vm.retry()
        runCurrent()
        assertEquals(1, repo.generateCalls)

        advanceTimeBy(1000)
        runCurrent()
        assertEquals(2, vm.state.value.retrySeconds)

        advanceTimeBy(2000)
        runCurrent()
        assertEquals(0, vm.state.value.retrySeconds)

        vm.retry()
        advanceUntilIdle()
        assertEquals(2, repo.generateCalls)
        assertEquals("Recovered", vm.state.value.generateResult?.result?.ideas?.first()?.title)
        assertEquals(2, repo.usageCalls)
    }

    @Test
    fun dailyLimitReachedSetsCanRetryFalseAndRefreshesUsage() = runTest {
        val repo = FakeAiRepository()
        repo.generateHandler = {
            throw HttpException(
                Response.error<Any>(
                    429,
                    """{"error":"DAILY_LIMIT_REACHED","message":"Daily limit reached"}"""
                        .toResponseBody("application/json".toMediaType())
                )
            )
        }
        val vm = buildVm(repo)
        vm.generate("CI")
        advanceUntilIdle()
        assertEquals(AiErrorCode.DAILY_LIMIT_REACHED, vm.state.value.error?.code)
        assertFalse(vm.state.value.error!!.canRetry)
        assertEquals(1, repo.usageCalls)
    }

    @Test
    fun doubleGenerateWhileLoadingSendsOneRequest() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeAiRepository()
        repo.generateHandler = {
            gate.await()
            AiResponse(GenerateIdeasResult(emptyList()), AiMeta("m", "FREE"))
        }
        val vm = buildVm(repo)
        vm.generate("Topic")
        runCurrent()
        assertTrue(vm.state.value.loading)
        vm.generate("Topic 2")
        runCurrent()
        assertEquals(1, repo.generateCalls)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun addGeneratedDeduplicatesClampsAndRespectsCanEdit() = runTest {
        val added = mutableListOf<Pair<String, String>>()
        val vm = buildVm(canEdit = true, addedOut = added)
        val item = GeneratedIdeaItem("T".repeat(300), "D".repeat(3000))
        vm.addGenerated(item)
        vm.addGenerated(item)
        assertEquals(1, added.size)
        assertEquals(200, added.first().first.length)
        assertEquals(2000, added.first().second.length)

        val readOnlyAdded = mutableListOf<Pair<String, String>>()
        val readOnlyUpdated = mutableListOf<Triple<String, String, String>>()
        val readOnlyVm = buildVm(canEdit = false, addedOut = readOnlyAdded, updatedOut = readOnlyUpdated)
        readOnlyVm.open("i1")
        readOnlyVm.improve("improve")
        advanceUntilIdle()
        readOnlyVm.addGenerated(GeneratedIdeaItem("A", "B"))
        readOnlyVm.applyImproved()
        assertTrue(readOnlyAdded.isEmpty())
        assertTrue(readOnlyUpdated.isEmpty())
    }

    @Test
    fun activeSummaryTextPrefersSummaryOverActionPlan() = runTest {
        val vm = buildVm()
        assertNull(vm.activeSummaryText)

        vm.open("i1")
        advanceUntilIdle()
        vm.actionPlan("Goal")
        advanceUntilIdle()
        assertEquals("Plan\n\n1. Step 1: Do it", vm.activeSummaryText)

        vm.summarize("Retro")
        advanceUntilIdle()
        assertEquals("Session summary", vm.activeSummaryText)
    }

    @Test
    fun openAndSelectIdeaClearStaleIdeaResultsWhenIdeaChanges() = runTest {
        val vm = buildVm()
        vm.open("i1")
        advanceUntilIdle()
        vm.improve("improve")
        vm.actionPlan("Goal")
        vm.risks()
        advanceUntilIdle()
        vm.applyImproved()
        vm.addImprovedAsNew()

        assertTrue(vm.state.value.improveResult != null)
        assertTrue(vm.state.value.actionPlanResult != null)
        assertTrue(vm.state.value.risksResult != null)
        assertTrue(vm.state.value.improveApplied)
        assertTrue(vm.state.value.improveAddedAsNew)

        // Switching idea via selectIdea clears stale idea results
        vm.selectIdea("i2")
        assertEquals("i2", vm.state.value.selectedIdeaId)
        assertNull(vm.state.value.improveResult)
        assertNull(vm.state.value.actionPlanResult)
        assertNull(vm.state.value.risksResult)
        assertFalse(vm.state.value.improveApplied)
        assertFalse(vm.state.value.improveAddedAsNew)

        // Populate again on i2, then open(null) switches to Room mode
        vm.improve("improve")
        advanceUntilIdle()
        assertTrue(vm.state.value.improveResult != null)
        vm.open(null)
        advanceUntilIdle()
        assertEquals(AiMode.Room, vm.state.value.mode)

        // Opening with a different idea clears stale results
        vm.open("i1")
        advanceUntilIdle()
        assertEquals(AiMode.Idea, vm.state.value.mode)
        assertEquals("i1", vm.state.value.selectedIdeaId)
        assertNull(vm.state.value.improveResult)
    }
}
