package com.mindspark.compose.features.notifications.data

import com.mindspark.compose.features.notifications.model.MarkAllReadResponse
import com.mindspark.compose.features.notifications.model.NotificationItem
import com.mindspark.compose.features.notifications.model.NotificationList
import com.mindspark.compose.features.notifications.model.UnreadCountResponse
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

interface NotificationApi {
    @GET("api/notifications")
    suspend fun list(
        @Query("limit") limit: Int = 30,
        @Query("unreadOnly") unreadOnly: Boolean = false
    ): NotificationList

    @GET("api/notifications/unread-count")
    suspend fun unreadCount(): UnreadCountResponse

    @PATCH("api/notifications/{id}/read")
    suspend fun markRead(@Path("id") id: String): NotificationItem

    @PATCH("api/notifications/read-all")
    suspend fun markAllRead(): MarkAllReadResponse

    @DELETE("api/notifications/{id}")
    suspend fun delete(@Path("id") id: String)
}
