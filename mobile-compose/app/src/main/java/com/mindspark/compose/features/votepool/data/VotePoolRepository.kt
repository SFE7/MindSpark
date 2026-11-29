package com.mindspark.compose.features.votepool.data

import com.mindspark.compose.features.votepool.model.CastVoteRequest
import com.mindspark.compose.features.votepool.model.CreateVotePoolRequest
import com.mindspark.compose.features.votepool.model.VotePool
import retrofit2.HttpException

interface VotePoolRepository {
    suspend fun active(roomId: String, includeLatestClosed: Boolean = true): VotePool?
    suspend fun create(
        roomId: String,
        title: String,
        votesPerParticipant: Int = 3,
        allowMultiple: Boolean = true
    ): VotePool
    suspend fun cast(roomId: String, poolId: String, ideaId: String): VotePool
    suspend fun remove(roomId: String, poolId: String, ideaId: String): VotePool
    suspend fun close(roomId: String, poolId: String): VotePool
}

class NetworkVotePoolRepository(
    private val api: VotePoolApi
) : VotePoolRepository {

    override suspend fun active(roomId: String, includeLatestClosed: Boolean): VotePool? {
        val response = api.active(roomId, includeLatestClosed)
        if (response.code() == 204) return null
        if (!response.isSuccessful) throw HttpException(response)
        return response.body()
    }

    override suspend fun create(
        roomId: String,
        title: String,
        votesPerParticipant: Int,
        allowMultiple: Boolean
    ): VotePool {
        return api.create(
            roomId,
            CreateVotePoolRequest(
                title = title,
                votesPerParticipant = votesPerParticipant,
                allowMultipleVotesPerIdea = allowMultiple
            )
        )
    }

    override suspend fun cast(roomId: String, poolId: String, ideaId: String): VotePool {
        return api.cast(roomId, poolId, CastVoteRequest(ideaId = ideaId))
    }

    override suspend fun remove(roomId: String, poolId: String, ideaId: String): VotePool {
        return api.remove(roomId, poolId, ideaId)
    }

    override suspend fun close(roomId: String, poolId: String): VotePool {
        return api.close(roomId, poolId)
    }
}
