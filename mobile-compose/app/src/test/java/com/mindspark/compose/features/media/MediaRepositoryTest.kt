package com.mindspark.compose.features.media

import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.mindspark.compose.features.media.data.MediaApi
import com.mindspark.compose.features.media.data.MediaRepository
import com.mindspark.compose.features.media.data.PreparedImage
import com.mindspark.compose.features.media.data.RoomMediaApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class MediaRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: MediaRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json { ignoreUnknownKeys = true }
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        repo = MediaRepository(
            mediaApi = retrofit.create(MediaApi::class.java),
            roomMediaApi = retrofit.create(RoomMediaApi::class.java),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `upload sends multipart form-data with part file and boundary header`() = runTest {
        val json = """{"mediaId":"m1","roomId":"r1","url":"/api/media/rooms/r1/m1","contentType":"image/jpeg","width":100,"height":80,"sizeBytes":4}"""
        server.enqueue(MockResponse().setResponseCode(201).setBody(json))

        val prepared = PreparedImage(byteArrayOf(1, 2, 3, 4), "image/jpeg", 100, 80)
        val res = repo.upload("r1", prepared)
        assertEquals("m1", res.mediaId)

        val req = server.takeRequest()
        val contentType = req.getHeader("Content-Type") ?: ""
        assertTrue("Expected multipart/form-data with boundary, got: $contentType", contentType.startsWith("multipart/form-data; boundary="))
        val bodyText = req.body.readUtf8()
        assertTrue(bodyText.contains("name=\"file\""))
    }

    @Test
    fun `download returns exact bytes`() = runTest {
        val expected = byteArrayOf(10, 20, 30, 40, 50)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(expected)))

        val actual = repo.download("r1", "m1")
        assertArrayEquals(expected, actual)
    }

    @Test
    fun `bundle parses room_media_bundle fixture`() = runTest {
        val fixture = javaClass.classLoader!!.getResource("fixtures/v2/room_media_bundle.json")!!.readText()
        server.enqueue(MockResponse().setResponseCode(200).setBody(fixture))

        val bundle = repo.bundle("r1")
        assertTrue(bundle.ideaAttachmentsByIdeaId.isNotEmpty() || bundle.canvasImages.isNotEmpty())
    }
}
