package com.mindspark.compose.features.sessions.model

import kotlinx.serialization.Serializable

enum class ExportFormat(val apiValue: String, val mimeType: String, val extension: String) {
    md("md", "text/markdown", "md"),
    json("json", "application/json", "json"),
    csv("csv", "text/csv", "csv")
}

@Serializable
data class ParticipantExportDto(
    val keycloakId: String = "",
    val displayName: String = "",
    val role: String = ""
)

@Serializable
data class CategoryExportDto(
    val id: Long = 0L,
    val name: String = "",
    val color: String? = null
)

@Serializable
data class CommentExportDto(
    val id: String = "",
    val authorName: String = "",
    val content: String = "",
    val parentCommentId: String? = null,
    val createdAt: String = ""
)

@Serializable
data class IdeaExportDto(
    val id: String = "",
    val title: String = "",
    val text: String = "",
    val categoryId: Long? = null,
    val categoryName: String? = null,
    val authorName: String = "",
    val authorKeycloakId: String? = null,
    val voteCount: Int = 0,
    val createdAt: String = "",
    val comments: List<CommentExportDto> = emptyList()
)

@Serializable
data class BackendRoomExportDto(
    val roomId: String = "",
    val roomName: String = "",
    val invitationCode: String = "",
    val closed: Boolean = false,
    val createdAt: String = "",
    val ownerKeycloakId: String = "",
    val ownerName: String = "",
    val participants: List<ParticipantExportDto> = emptyList(),
    val categories: List<CategoryExportDto> = emptyList(),
    val ideas: List<IdeaExportDto> = emptyList()
)

@Serializable
data class CreateSnapshotRequest(
    val roomId: String = "",
    val title: String? = null,
    val notes: String? = null,
    val aiSummary: String? = null
)

@Serializable
data class SessionSnapshotSummary(
    val id: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val invitationCode: String = "",
    val title: String = "",
    val notes: String? = null,
    val savedByUserId: String = "",
    val savedByName: String? = null,
    val ownerUserId: String = "",
    val ideaCount: Int = 0,
    val categoryCount: Int = 0,
    val totalVotes: Int = 0,
    val participantCount: Int = 0,
    val createdAt: String = "",
    val hasAiSummary: Boolean = false
)

@Serializable
data class SessionSnapshotDetail(
    val id: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val invitationCode: String = "",
    val title: String = "",
    val notes: String? = null,
    val savedByUserId: String = "",
    val savedByName: String? = null,
    val ownerUserId: String = "",
    val ideaCount: Int = 0,
    val categoryCount: Int = 0,
    val totalVotes: Int = 0,
    val participantCount: Int = 0,
    val createdAt: String = "",
    val hasAiSummary: Boolean = false,
    val aiSummary: String? = null,
    val snapshotData: BackendRoomExportDto = BackendRoomExportDto()
)

data class ExportedFile(
    val filename: String,
    val bytes: ByteArray,
    val mimeType: String
)
