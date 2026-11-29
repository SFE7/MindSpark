package com.mindspark.compose.features.notifications.data

import com.mindspark.compose.features.notifications.model.NotificationItem
import com.mindspark.compose.features.notifications.model.NotificationList

interface NotificationRepository {
    suspend fun list(limit: Int = 30, unreadOnly: Boolean = false): NotificationList
    suspend fun unreadCount(): Int
    suspend fun markRead(id: String): NotificationItem
    suspend fun markAllRead()
    suspend fun delete(id: String)
}

class NetworkNotificationRepository(
    private val api: NotificationApi
) : NotificationRepository {
    override suspend fun list(limit: Int, unreadOnly: Boolean): NotificationList =
        api.list(limit, unreadOnly)

    override suspend fun unreadCount(): Int =
        api.unreadCount().unreadCount

    override suspend fun markRead(id: String): NotificationItem =
        api.markRead(id)

    override suspend fun markAllRead() {
        api.markAllRead()
    }

    override suspend fun delete(id: String) {
        api.delete(id)
    }
}
