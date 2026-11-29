package com.mindspark.compose.features.media.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaUploadResponse(
    val mediaId: String = "",
    val roomId: String = "",
    val url: String = "",
    val contentType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
)

@Serializable
data class IdeaAttachment(
    val id: String = "",
    val roomId: String = "",
    val ideaId: String = "",
    val mediaId: String = "",
    val contentType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val uploadedById: Long? = null,
    val uploadedBySub: String? = null,
    val uploadedByName: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class CanvasImage(
    val id: String = "",
    val roomId: String = "",
    val mediaId: String = "",
    val contentType: String = "",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val width: Double = 0.0,
    val height: Double = 0.0,
    val naturalWidth: Int = 0,
    val naturalHeight: Int = 0,
    val zIndex: Int = 1,
    val uploadedById: Long? = null,
    val uploadedBySub: String? = null,
    val uploadedByName: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class RoomMediaBundle(
    val ideaAttachmentsByIdeaId: Map<String, List<IdeaAttachment>> = emptyMap(),
    val canvasImages: List<CanvasImage> = emptyList(),
)

@Serializable
data class CreateIdeaAttachmentRequest(
    val mediaId: String,
    val contentType: String,
    val width: Int,
    val height: Int,
)

@Serializable
data class CreateCanvasImageRequest(
    val mediaId: String,
    val contentType: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val naturalWidth: Int,
    val naturalHeight: Int,
    val zIndex: Int = 1,
)

@Serializable
data class UpdateCanvasImageRequest(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val zIndex: Int = 1,
)
