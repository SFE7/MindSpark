package com.mindspark.compose.features.votepool.data

import com.mindspark.compose.features.votepool.model.CastVoteRequest
import com.mindspark.compose.features.votepool.model.CreateVotePoolRequest
import com.mindspark.compose.features.votepool.model.VotePool
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface VotePoolApi {
    @GET("api/rooms/{roomId}/vote-pools/active")
    suspend fun active(
        @Path("roomId") roomId: String,
        @Query("includeLatestClosed") includeLatestClosed: Boolean = true
    ): Response<VotePool>

    @POST("api/rooms/{roomId}/vote-pools")
    suspend fun create(
        @Path("roomId") roomId: String,
        @Body request: CreateVotePoolRequest
    ): VotePool

    @POST("api/rooms/{roomId}/vote-pools/{poolId}/votes")
    suspend fun cast(
        @Path("roomId") roomId: String,
        @Path("poolId") poolId: String,
        @Body request: CastVoteRequest
    ): VotePool

    @DELETE("api/rooms/{roomId}/vote-pools/{poolId}/votes/{ideaId}")
    suspend fun remove(
        @Path("roomId") roomId: String,
        @Path("poolId") poolId: String,
        @Path("ideaId") ideaId: String
    ): VotePool

    @POST("api/rooms/{roomId}/vote-pools/{poolId}/close")
    suspend fun close(
        @Path("roomId") roomId: String,
        @Path("poolId") poolId: String
    ): VotePool
}
