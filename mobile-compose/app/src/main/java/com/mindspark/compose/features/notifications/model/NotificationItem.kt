package com.mindspark.compose.features.notifications.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class NotificationItem(
    val id: String,
    val eventId: String = "",
    val userId: String = "",
    val eventType: String = "",
    val title: String,
    val message: String,
    val actionUrl: String? = null,
    val metadata: JsonObject? = null,
    val isRead: Boolean = false,
    val createdAt: String
)

@Serializable
data class NotificationList(
    val items: List<NotificationItem>,
    val unreadCount: Int
)

@Serializable
data class UnreadCountResponse(
    val unreadCount: Int
)

@Serializable
data class MarkAllReadResponse(
    val updatedCount: Int = 0
)
