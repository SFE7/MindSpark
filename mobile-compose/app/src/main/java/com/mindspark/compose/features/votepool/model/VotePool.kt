package com.mindspark.compose.features.votepool.model

import kotlinx.serialization.Serializable

enum class VotePoolStatus {
    OPEN,
    CLOSED
}

@Serializable
data class VotePoolTally(
    val ideaId: String = "",
    val ideaTitle: String = "",
    val poolVotes: Int = 0
)

@Serializable
data class VotePool(
    val id: String = "",
    val roomId: String = "",
    val title: String = "",
    val votesPerParticipant: Int = 3,
    val allowMultipleVotesPerIdea: Boolean = true,
    val status: String = "CLOSED",
    val createdById: Long? = null,
    val createdBySub: String? = null,
    val createdByName: String? = null,
    val createdAt: String = "",
    val closedAt: String? = null,
    val myVotesUsed: Int = 0,
    val myVotesRemaining: Int = 0,
    val myVotesByIdeaId: Map<String, Int> = emptyMap(),
    val tallies: List<VotePoolTally> = emptyList()
) {
    val poolStatus: VotePoolStatus
        get() = if (status.equals("OPEN", ignoreCase = true)) {
            VotePoolStatus.OPEN
        } else {
            VotePoolStatus.CLOSED
        }
}

@Serializable
data class CreateVotePoolRequest(
    val title: String,
    val votesPerParticipant: Int? = null,
    val allowMultipleVotesPerIdea: Boolean? = null
)

@Serializable
data class CastVoteRequest(
    val ideaId: String
)
