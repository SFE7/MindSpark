package com.mindspark.compose.features.notifications

import com.mindspark.compose.features.notifications.data.NetworkNotificationRepository
import com.mindspark.compose.features.notifications.data.NotificationApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class NotificationRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: NetworkNotificationRepository

    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(NotificationApi::class.java)
        repo = NetworkNotificationRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `list calls GET api notifications with limit and unreadOnly`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"items":[],"unreadCount":2}"""
            )
        )

        val result = repo.list(limit = 30, unreadOnly = false)
        val req = server.takeRequest()

        assertEquals("GET", req.method)
        assertEquals("/api/notifications?limit=30&unreadOnly=false", req.path)
        assertEquals(2, result.unreadCount)
    }

    @Test
    fun `unreadCount calls GET api notifications unread-count`() = runTest {
        server.enqueue(MockResponse().setBody("""{"unreadCount":5}"""))

        val count = repo.unreadCount()
        val req = server.takeRequest()

        assertEquals("GET", req.method)
        assertEquals("/api/notifications/unread-count", req.path)
        assertEquals(5, count)
    }

    @Test
    fun `markRead calls PATCH api notifications id read`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"id":"n1","eventId":"e1","userId":"u1","eventType":"ROOM_CLOSED","title":"Closed","message":"Msg","isRead":true,"createdAt":"2026-11-29T15:00:00Z"}"""
            )
        )

        val item = repo.markRead("n1")
        val req = server.takeRequest()

        assertEquals("PATCH", req.method)
        assertEquals("/api/notifications/n1/read", req.path)
        assertTrue(item.isRead)
    }

    @Test
    fun `markAllRead calls PATCH api notifications read-all`() = runTest {
        server.enqueue(MockResponse().setBody("""{"updatedCount":3}"""))

        repo.markAllRead()
        val req = server.takeRequest()

        assertEquals("PATCH", req.method)
        assertEquals("/api/notifications/read-all", req.path)
    }

    @Test
    fun `delete calls DELETE api notifications id`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))

        repo.delete("n1")
        val req = server.takeRequest()

        assertEquals("DELETE", req.method)
        assertEquals("/api/notifications/n1", req.path)
    }
}
