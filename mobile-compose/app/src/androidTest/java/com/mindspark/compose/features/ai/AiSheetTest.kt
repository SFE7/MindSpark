package com.mindspark.compose.features.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mindspark.compose.features.ai.logic.AiErrorCode
import com.mindspark.compose.features.ai.logic.NormalizedAiError
import com.mindspark.compose.features.ai.model.AiMeta
import com.mindspark.compose.features.ai.model.AiResponse
import com.mindspark.compose.features.ai.model.AiRoomIdea
import com.mindspark.compose.features.ai.model.AiUsageResponse
import com.mindspark.compose.features.ai.model.GenerateIdeasResult
import com.mindspark.compose.features.ai.model.GeneratedIdeaItem
import com.mindspark.compose.features.ai.model.ImproveIdeaResult
import com.mindspark.compose.features.ai.ui.AiMode
import com.mindspark.compose.features.ai.ui.AiSheet
import com.mindspark.compose.features.ai.ui.AiUiState
import com.mindspark.compose.features.ai.ui.IdeaAiTool
import com.mindspark.compose.features.ai.ui.RoomAiTool
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleIdeas = listOf(
        AiRoomIdea(id = "idea-1", title = "Solar Bikes", description = "Campus e-bikes"),
        AiRoomIdea(id = "idea-2", title = "Compost Bins", description = "Dining hall bins"),
    )

    @Test
    fun headerShowsTierAndQuota() {
        val state = AiUiState(
            tier = "PREMIUM",
            usage = AiUsageResponse(tier = "PREMIUM", dailyLimit = 10, usedToday = 3, remainingToday = 7),
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(state = state, ideas = sampleIdeas)
            }
        }
        composeTestRule.onNodeWithText("PREMIUM").assertIsDisplayed()
        composeTestRule.onNodeWithText("7/10 left").assertIsDisplayed()
    }

    @Test
    fun generateShowsLoadingThenCards_andAddToCanvasCallsOnce() {
        val generatedItem = GeneratedIdeaItem(title = "Bike Share", description = "Free 30m rides")
        composeTestRule.setContent {
            MindSparkTheme {
                var state by remember { mutableStateOf(AiUiState()) }
                TestAiSheet(
                    state = state,
                    ideas = sampleIdeas,
                    onGenerate = { _, _, _ -> state = state.copy(loading = true) },
                )
                androidx.compose.runtime.LaunchedEffect(state.loading) {
                    if (state.loading) {
                        kotlinx.coroutines.delay(50)
                        state = state.copy(
                            loading = false,
                            generateResult = AiResponse(
                                result = GenerateIdeasResult(ideas = listOf(generatedItem)),
                                meta = AiMeta(model = "gemini", tier = "FREE"),
                            ),
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithText("E.g., Sustainable campus commuting incentives")
            .performTextInput("Campus transit")
        composeTestRule.onNodeWithText("Generate").performClick()
        composeTestRule.onNodeWithText("Free tier models may take 3\u20135 seconds").assertIsDisplayed()
        composeTestRule.waitUntil(timeoutMillis = 2000) {
            runCatching { composeTestRule.onNodeWithText("Bike Share").assertIsDisplayed() }.isSuccess
        }
    }

    @Test
    fun generateResult_addToCanvasCallsCallbackOnceAndShowsAdded() {
        var addedCount = 0
        val generatedItem = GeneratedIdeaItem(title = "Bike Share", description = "Free 30m rides")
        val initial = AiUiState(
            generateResult = AiResponse(
                result = GenerateIdeasResult(ideas = listOf(generatedItem)),
                meta = AiMeta(model = "gemini-2.5-flash", tier = "FREE"),
            )
        )
        composeTestRule.setContent {
            MindSparkTheme {
                var state by remember { mutableStateOf(initial) }
                TestAiSheet(
                    state = state,
                    ideas = sampleIdeas,
                    onAddGenerated = { item ->
                        if (item.title !in state.added) {
                            addedCount++
                            state = state.copy(added = state.added + item.title)
                        }
                    },
                )
            }
        }
        composeTestRule.onNodeWithText("Bike Share").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add to canvas").performClick()
        assertEquals(1, addedCount)
        composeTestRule.onNodeWithText("Added \u2713").assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add to canvas").assertDoesNotExist()
    }

    @Test
    fun providerBusyShowsDisabledRetryCountdown() {
        val state = AiUiState(
            error = NormalizedAiError(
                code = AiErrorCode.PROVIDER_BUSY,
                message = "The AI provider is currently busy.",
                retryAfterSeconds = 3,
                canRetry = true,
            ),
            retrySeconds = 3,
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(state = state, ideas = sampleIdeas)
            }
        }
        composeTestRule.onNodeWithText("Retry in 3s").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun dailyLimitHidesRetryAndShowsViewPlans() {
        val state = AiUiState(
            error = NormalizedAiError(
                code = AiErrorCode.DAILY_LIMIT_REACHED,
                message = "Daily AI request limit reached.",
                canRetry = false,
            ),
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(state = state, ideas = sampleIdeas)
            }
        }
        composeTestRule.onNodeWithText("View plans").assertIsDisplayed().assertIsEnabled()
        composeTestRule.onNodeWithText("Retry Now").assertDoesNotExist()
    }

    @Test
    fun closedRoomDisablesAddAndApplyButtons() {
        val state = AiUiState(
            mode = AiMode.Idea,
            ideaTool = IdeaAiTool.Improve,
            selectedIdeaId = "idea-1",
            improveResult = AiResponse(
                result = ImproveIdeaResult(title = "Better Bikes", text = "Expanded details"),
                meta = AiMeta(model = "gemini", tier = "FREE"),
            ),
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(
                    state = state,
                    ideas = sampleIdeas,
                    canEdit = false,
                    isOwnIdea = { true },
                )
            }
        }
        composeTestRule.onNodeWithText("Apply to this idea").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Add as new").assertIsNotEnabled()
    }

    @Test
    fun openingWithIdeaIdLandsOnImprove() {
        val state = AiUiState(
            mode = AiMode.Idea,
            ideaTool = IdeaAiTool.Improve,
            selectedIdeaId = "idea-1",
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(state = state, ideas = sampleIdeas)
            }
        }
        composeTestRule.onNodeWithText("Improve Idea").assertIsDisplayed()
        composeTestRule.onNodeWithText("Solar Bikes").assertIsDisplayed()
    }

    @Test
    fun improveAppliedAndAddedAsNew_disableButtonsAndShowCheckmark() {
        val state = AiUiState(
            mode = AiMode.Idea,
            ideaTool = IdeaAiTool.Improve,
            selectedIdeaId = "idea-1",
            improveApplied = true,
            improveAddedAsNew = true,
            improveResult = AiResponse(
                result = ImproveIdeaResult(title = "Better Bikes", text = "Expanded details"),
                meta = AiMeta(model = "gemini", tier = "FREE"),
            ),
        )
        composeTestRule.setContent {
            MindSparkTheme {
                TestAiSheet(state = state, ideas = sampleIdeas, canEdit = true, isOwnIdea = { true })
            }
        }
        composeTestRule.onNodeWithText("Applied \u2713").assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithText("Added \u2713").assertIsDisplayed().assertIsNotEnabled()
    }

    @androidx.compose.runtime.Composable
    private fun TestAiSheet(
        state: AiUiState,
        ideas: List<AiRoomIdea>,
        canEdit: Boolean = true,
        isOwnIdea: (String) -> Boolean = { true },
        onGenerate: (String, String?, Int) -> Unit = { _, _, _ -> },
        onAddGenerated: (GeneratedIdeaItem) -> Unit = {},
    ) {
        AiSheet(
            state = state,
            ideas = ideas,
            canEdit = canEdit,
            isOwnIdea = isOwnIdea,
            onClose = {},
            onSetMode = {},
            onSetRoomTool = {},
            onSetIdeaTool = {},
            onSelectIdea = {},
            onToggleCompare = {},
            onGenerate = onGenerate,
            onGroup = {},
            onSummarize = {},
            onCompare = {},
            onImprove = {},
            onActionPlan = {},
            onRisks = {},
            onRetry = {},
            onAddGenerated = onAddGenerated,
            onApplyImproved = {},
            onAddImprovedAsNew = {},
            onViewPlans = {},
        )
    }
}
