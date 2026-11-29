package com.mindspark.compose.features.sessions.data

import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface SessionApi {
    @GET("api/sessions/snapshots")
    suspend fun list(
        @Query("roomId") roomId: String? = null,
        @Query("q") q: String? = null
    ): List<SessionSnapshotSummary>

    @GET("api/sessions/snapshots/{id}")
    suspend fun get(@Path("id") id: String): SessionSnapshotDetail

    @POST("api/sessions/snapshots")
    suspend fun save(@Body request: CreateSnapshotRequest): SessionSnapshotDetail

    @DELETE("api/sessions/snapshots/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    @Streaming
    @GET("api/sessions/snapshots/{id}/export")
    suspend fun exportSnapshot(
        @Path("id") id: String,
        @Query("format") format: String
    ): Response<ResponseBody>

    @Streaming
    @GET("api/sessions/rooms/{roomId}/export")
    suspend fun exportLiveRoom(
        @Path("roomId") roomId: String,
        @Query("format") format: String
    ): Response<ResponseBody>
}
