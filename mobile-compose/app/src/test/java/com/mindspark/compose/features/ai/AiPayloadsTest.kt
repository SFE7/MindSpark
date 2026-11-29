package com.mindspark.compose.features.ai

import com.mindspark.compose.features.ai.logic.AiCaps
import com.mindspark.compose.features.ai.logic.AiPayloadResult
import com.mindspark.compose.features.ai.logic.buildActionPlanRequest
import com.mindspark.compose.features.ai.logic.buildCompareRequest
import com.mindspark.compose.features.ai.logic.buildGenerateRequest
import com.mindspark.compose.features.ai.logic.buildGroupRequest
import com.mindspark.compose.features.ai.logic.buildRisksRequest
import com.mindspark.compose.features.ai.logic.buildSummarizeRequest
import com.mindspark.compose.features.ai.logic.clampIdeaText
import com.mindspark.compose.features.ai.logic.ideaText
import com.mindspark.compose.features.ai.model.AiIdeaCategory
import com.mindspark.compose.features.ai.model.AiRoomIdea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPayloadsTest {

    @Test
    fun clampIdeaTextCapsAt200And2000() {
        val (title, desc) = clampIdeaText("t".repeat(300), "d".repeat(3000))
        assertEquals(200, title.length)
        assertEquals(2000, desc.length)
    }

    @Test
    fun ideaTextFormatsWithoutTruncatingToMaxIdeaChars() {
        val longTitle = "A".repeat(350)
        val idea = AiRoomIdea(id = "1", title = longTitle, description = "desc")
        assertEquals("$longTitle: desc", ideaText(idea))
        assertEquals("Untitled", ideaText(AiRoomIdea(id = "2")))
    }

    @Test
    fun buildersEnforceCapsAndWebSelectionRules() {
        assertTrue(buildGenerateRequest("   ", null, 5) is AiPayloadResult.Invalid)
        assertTrue(buildGenerateRequest("a".repeat(AiCaps.MAX_TOPIC_CHARS + 1), null, 5) is AiPayloadResult.Invalid)
        val gen = buildGenerateRequest("Topic", null, 99) as AiPayloadResult.Valid
        assertEquals(AiCaps.GENERATE_MAX_COUNT, gen.request.count)

        assertTrue(buildGroupRequest(listOf(AiRoomIdea("1", title = "One"))) is AiPayloadResult.Invalid)
        val many = (1..35).map { AiRoomIdea("$it", title = "Idea $it", voteCount = it, category = AiIdeaCategory(1L, "Cat")) }
        val grp = buildGroupRequest(many) as AiPayloadResult.Valid
        assertEquals(AiCaps.GROUP_MAX_IDEAS, grp.request.ideas.size)

        val sum = buildSummarizeRequest("Sprint", many) as AiPayloadResult.Valid
        assertEquals(AiCaps.SUMMARIZE_MAX_IDEAS, sum.request.ideas.size)
        assertEquals(1, sum.request.ideas.first().votes)
        assertEquals("Cat", sum.request.ideas.first().category)

        assertTrue(buildCompareRequest(many, listOf("1")) is AiPayloadResult.Invalid)
        assertTrue(buildCompareRequest(many, listOf("1", "2", "3", "4", "5")) is AiPayloadResult.Invalid)
        val cmp = buildCompareRequest(many, listOf("1", "2")) as AiPayloadResult.Valid
        assertEquals(2, cmp.request.ideas.size)

        val plan = buildActionPlanRequest(many.first(), "Ship") as AiPayloadResult.Valid
        assertEquals(1, plan.request.ideas.size)

        val risks = buildRisksRequest(many.first(), "Prod") as AiPayloadResult.Valid
        assertEquals("1", risks.request.idea.id)
    }
}
