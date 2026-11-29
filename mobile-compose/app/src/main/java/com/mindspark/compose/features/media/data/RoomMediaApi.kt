package com.mindspark.compose.features.media.data

import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.CreateCanvasImageRequest
import com.mindspark.compose.features.media.model.CreateIdeaAttachmentRequest
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.media.model.UpdateCanvasImageRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface RoomMediaApi {
    @GET("/api/rooms/{roomId}/attachments")
    suspend fun bundle(@Path("roomId") roomId: String): RoomMediaBundle

    @POST("/api/rooms/{roomId}/ideas/{ideaId}/attachments")
    suspend fun addAttachment(
        @Path("roomId") roomId: String,
        @Path("ideaId") ideaId: String,
        @Body body: CreateIdeaAttachmentRequest,
    ): IdeaAttachment

    @DELETE("/api/rooms/{roomId}/ideas/{ideaId}/attachments/{attachmentId}")
    suspend fun deleteAttachment(
        @Path("roomId") roomId: String,
        @Path("ideaId") ideaId: String,
        @Path("attachmentId") attachmentId: String,
    ): Response<Unit>

    @POST("/api/rooms/{roomId}/canvas-images")
    suspend fun addCanvasImage(
        @Path("roomId") roomId: String,
        @Body body: CreateCanvasImageRequest,
    ): CanvasImage

    @PATCH("/api/rooms/{roomId}/canvas-images/{imageId}")
    suspend fun updateCanvasImage(
        @Path("roomId") roomId: String,
        @Path("imageId") imageId: String,
        @Body body: UpdateCanvasImageRequest,
    ): CanvasImage

    @DELETE("/api/rooms/{roomId}/canvas-images/{imageId}")
    suspend fun deleteCanvasImage(
        @Path("roomId") roomId: String,
        @Path("imageId") imageId: String,
    ): Response<Unit>
}
