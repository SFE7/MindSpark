package com.mindspark.compose.features.media.data

import com.mindspark.compose.features.media.model.CanvasImage
import com.mindspark.compose.features.media.model.CreateCanvasImageRequest
import com.mindspark.compose.features.media.model.CreateIdeaAttachmentRequest
import com.mindspark.compose.features.media.model.IdeaAttachment
import com.mindspark.compose.features.media.model.MediaUploadResponse
import com.mindspark.compose.features.media.model.RoomMediaBundle
import com.mindspark.compose.features.media.model.UpdateCanvasImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

interface MediaRepository {
    suspend fun upload(roomId: String, prepared: PreparedImage): MediaUploadResponse
    suspend fun download(roomId: String, mediaId: String): ByteArray
    suspend fun bundle(roomId: String): RoomMediaBundle
    suspend fun addAttachment(roomId: String, ideaId: String, upload: MediaUploadResponse): IdeaAttachment
    suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String)
    suspend fun addCanvasImage(
        roomId: String,
        mediaId: String,
        contentType: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        naturalWidth: Int,
        naturalHeight: Int,
        zIndex: Int = 1,
    ): CanvasImage
    suspend fun updateCanvasImage(
        roomId: String,
        imageId: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        zIndex: Int = 1,
    ): CanvasImage
    suspend fun deleteCanvasImage(roomId: String, imageId: String)

    companion object {
        operator fun invoke(mediaApi: MediaApi, roomMediaApi: RoomMediaApi): MediaRepository =
            NetworkMediaRepository(mediaApi, roomMediaApi)
    }
}

class NetworkMediaRepository(
    private val mediaApi: MediaApi,
    private val roomMediaApi: RoomMediaApi,
) : MediaRepository {

    override suspend fun upload(roomId: String, prepared: PreparedImage): MediaUploadResponse {
        val ext = when (prepared.mime.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val body = prepared.bytes.toRequestBody(prepared.mime.toMediaType())
        val part = MultipartBody.Part.createFormData("file", "upload.$ext", body)
        return mediaApi.upload(roomId, part)
    }

    override suspend fun download(roomId: String, mediaId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val response = mediaApi.download(roomId, mediaId)
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            response.body()?.bytes() ?: ByteArray(0)
        }

    override suspend fun bundle(roomId: String): RoomMediaBundle =
        roomMediaApi.bundle(roomId)

    override suspend fun addAttachment(
        roomId: String,
        ideaId: String,
        upload: MediaUploadResponse,
    ): IdeaAttachment = roomMediaApi.addAttachment(
        roomId = roomId,
        ideaId = ideaId,
        body = CreateIdeaAttachmentRequest(
            mediaId = upload.mediaId,
            contentType = upload.contentType,
            width = upload.width,
            height = upload.height,
        ),
    )

    override suspend fun deleteAttachment(roomId: String, ideaId: String, attachmentId: String) {
        val response = roomMediaApi.deleteAttachment(roomId, ideaId, attachmentId)
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    override suspend fun addCanvasImage(
        roomId: String,
        mediaId: String,
        contentType: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        naturalWidth: Int,
        naturalHeight: Int,
        zIndex: Int,
    ): CanvasImage = roomMediaApi.addCanvasImage(
        roomId = roomId,
        body = CreateCanvasImageRequest(
            mediaId = mediaId,
            contentType = contentType,
            x = x,
            y = y,
            width = width,
            height = height,
            naturalWidth = naturalWidth,
            naturalHeight = naturalHeight,
            zIndex = zIndex,
        ),
    )

    override suspend fun updateCanvasImage(
        roomId: String,
        imageId: String,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        zIndex: Int,
    ): CanvasImage = roomMediaApi.updateCanvasImage(
        roomId = roomId,
        imageId = imageId,
        body = UpdateCanvasImageRequest(
            x = x,
            y = y,
            width = width,
            height = height,
            zIndex = zIndex,
        ),
    )

    override suspend fun deleteCanvasImage(roomId: String, imageId: String) {
        val response = roomMediaApi.deleteCanvasImage(roomId, imageId)
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }
}
