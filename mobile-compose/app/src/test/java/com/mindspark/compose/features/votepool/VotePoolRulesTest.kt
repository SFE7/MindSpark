package com.mindspark.compose.features.votepool

import com.mindspark.compose.features.votepool.logic.CastCheck
import com.mindspark.compose.features.votepool.logic.VotePoolRules
import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.votepool.model.VotePoolTally
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VotePoolRulesTest {

    private fun openPool(
        myVotesRemaining: Int = 2,
        allowMultiple: Boolean = true,
        myVotesByIdeaId: Map<String, Int> = emptyMap(),
        status: String = "OPEN",
        tallies: List<VotePoolTally> = emptyList()
    ) = VotePool(
        id = "p1",
        roomId = "r1",
        title = "Priorities",
        votesPerParticipant = 3,
        allowMultipleVotesPerIdea = allowMultiple,
        status = status,
        myVotesUsed = 3 - myVotesRemaining,
        myVotesRemaining = myVotesRemaining,
        myVotesByIdeaId = myVotesByIdeaId,
        tallies = tallies
    )

    @Test
    fun `clampVotes constrains between 1 and 20`() {
        assertEquals(1, VotePoolRules.clampVotes(0))
        assertEquals(1, VotePoolRules.clampVotes(-5))
        assertEquals(3, VotePoolRules.clampVotes(3))
        assertEquals(20, VotePoolRules.clampVotes(25))
    }

    @Test
    fun `canCast returns NoVotesLeft when remaining is 0`() {
        val pool = openPool(myVotesRemaining = 0)
        val result = VotePoolRules.canCast(pool, "i1", canEdit = true)
        assertTrue(result is CastCheck.NoVotesLeft)
        assertEquals("You have used all your pool votes.", (result as CastCheck.NoVotesLeft).message)
    }

    @Test
    fun `canCast returns OnlyOnePerIdea when allowMultiple is false and already voted`() {
        val pool = openPool(
            myVotesRemaining = 2,
            allowMultiple = false,
            myVotesByIdeaId = mapOf("i1" to 1)
        )
        val result = VotePoolRules.canCast(pool, "i1", canEdit = true)
        assertTrue(result is CastCheck.OnlyOnePerIdea)
        assertEquals("Only 1 vote per idea is allowed in this pool.", (result as CastCheck.OnlyOnePerIdea).message)
    }

    @Test
    fun `canCast returns Locked when canEdit is false or pool is closed`() {
        val pool = openPool(myVotesRemaining = 2, status = "OPEN")
        assertEquals(CastCheck.Locked, VotePoolRules.canCast(pool, "i1", canEdit = false))
        assertEquals(CastCheck.Locked, VotePoolRules.canCast(openPool(status = "CLOSED"), "i1", canEdit = true))
        assertEquals(CastCheck.Locked, VotePoolRules.canCast(openPool(status = "UNKNOWN"), "i1", canEdit = true))
    }

    @Test
    fun `canCast returns Allowed when valid`() {
        val pool = openPool(myVotesRemaining = 2, allowMultiple = true, myVotesByIdeaId = mapOf("i1" to 1))
        assertEquals(CastCheck.Allowed, VotePoolRules.canCast(pool, "i1", canEdit = true))
    }

    @Test
    fun `rankedTallies sorts descending and preserves order on ties`() {
        val t1 = VotePoolTally("i1", "First", 2)
        val t2 = VotePoolTally("i2", "Second", 5)
        val t3 = VotePoolTally("i3", "Third", 2)
        val ranked = VotePoolRules.rankedTallies(openPool(tallies = listOf(t1, t2, t3)))
        assertEquals(listOf(t2, t1, t3), ranked)
    }
}
