package com.mindspark.compose.features.votepool

import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.mindspark.compose.features.votepool.data.NetworkVotePoolRepository
import com.mindspark.compose.features.votepool.data.VotePoolApi
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class VotePoolRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: NetworkVotePoolRepository

    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(VotePoolApi::class.java)
        repo = NetworkVotePoolRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `active returns null on 204`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))

        val pool = repo.active("room-1", includeLatestClosed = true)

        assertNull(pool)
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/api/rooms/room-1/vote-pools/active?includeLatestClosed=true", req.path)
    }

    @Test
    fun `active returns pool on 200`() = runBlocking {
        val body = javaClass.classLoader!!.getResource("fixtures/v2/vote_pool_open.json")!!.readText()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val pool = repo.active("room-1", includeLatestClosed = true)

        assertNotNull(pool)
        assertEquals("Top Priorities", pool?.title)
        assertEquals(2, pool?.myVotesRemaining)
        assertEquals(1, pool?.myVotesByIdeaId?.get("33333333-3333-3333-3333-333333333333"))
    }
}
