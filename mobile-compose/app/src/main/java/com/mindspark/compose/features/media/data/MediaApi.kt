package com.mindspark.compose.features.media.data

import com.mindspark.compose.features.media.model.MediaUploadResponse
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming

interface MediaApi {
    @Multipart
    @POST("/api/media/rooms/{roomId}")
    suspend fun upload(
        @Path("roomId") roomId: String,
        @Part file: MultipartBody.Part,
    ): MediaUploadResponse

    @Streaming
    @GET("/api/media/rooms/{roomId}/{mediaId}")
    suspend fun download(
        @Path("roomId") roomId: String,
        @Path("mediaId") mediaId: String,
    ): Response<ResponseBody>

    @DELETE("/api/media/rooms/{roomId}/{mediaId}")
    suspend fun delete(
        @Path("roomId") roomId: String,
        @Path("mediaId") mediaId: String,
    ): Response<Unit>
}
