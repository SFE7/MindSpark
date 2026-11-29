package com.mindspark.compose.features.votepool.logic

import com.mindspark.compose.features.votepool.model.VotePool
import com.mindspark.compose.features.votepool.model.VotePoolStatus
import com.mindspark.compose.features.votepool.model.VotePoolTally

sealed interface CastCheck {
    data object Allowed : CastCheck
    data class NoVotesLeft(val message: String = "You have used all your pool votes.") : CastCheck
    data class OnlyOnePerIdea(val message: String = "Only 1 vote per idea is allowed in this pool.") : CastCheck
    data object Locked : CastCheck
}

object VotePoolRules {
    fun clampVotes(n: Int): Int = n.coerceIn(1, 20)

    fun canCast(pool: VotePool?, ideaId: String, canEdit: Boolean): CastCheck {
        if (!canEdit || pool == null || pool.poolStatus != VotePoolStatus.OPEN) {
            return CastCheck.Locked
        }
        if (pool.myVotesRemaining <= 0) {
            return CastCheck.NoVotesLeft()
        }
        val currentForIdea = pool.myVotesByIdeaId[ideaId] ?: 0
        if (!pool.allowMultipleVotesPerIdea && currentForIdea >= 1) {
            return CastCheck.OnlyOnePerIdea()
        }
        return CastCheck.Allowed
    }

    fun rankedTallies(pool: VotePool): List<VotePoolTally> {
        return pool.tallies.sortedByDescending { it.poolVotes }
    }
}
