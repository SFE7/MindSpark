package com.mindspark.compose.features.sessions

import com.mindspark.compose.features.sessions.data.SessionApi
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

private class FakeSessionApi : SessionApi {
    var lastRoomId: String? = "UNSET"
    var lastQuery: String? = "UNSET"

    override suspend fun list(roomId: String?, q: String?): List<SessionSnapshotSummary> {
        lastRoomId = roomId
        lastQuery = q
        return emptyList()
    }

    override suspend fun get(id: String): SessionSnapshotDetail {
        error("unused")
    }

    override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail {
        error("unused")
    }

    override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)

    override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> {
        return Response.success(
            "hello".toResponseBody("text/markdown".toMediaType()),
            okhttp3.Headers.headersOf("Content-Disposition", "attachment; filename=\"report.md\"")
        )
    }

    override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> {
        return Response.success(
            "{}".toResponseBody("application/json".toMediaType())
        )
    }
}

class SessionRepositoryTest {

    @Test
    fun `list omits blank roomId and q`() = runBlocking {
        val api = FakeSessionApi()
        val repo = SessionRepository(api)
        repo.list("   ", "")
        assertNull(api.lastRoomId)
        assertNull(api.lastQuery)
    }

    @Test
    fun `list trims non-blank roomId and q`() = runBlocking {
        val api = FakeSessionApi()
        val repo = SessionRepository(api)
        repo.list(" r1 ", " retro ")
        assertEquals("r1", api.lastRoomId)
        assertEquals("retro", api.lastQuery)
    }

    @Test
    fun `exportSnapshot extracts filename and bytes`() = runBlocking {
        val repo = SessionRepository(FakeSessionApi())
        val file = repo.exportSnapshot("s1", ExportFormat.md)
        assertEquals("report.md", file.filename)
        assertEquals("text/markdown", file.mimeType)
        assertEquals("hello", file.bytes.decodeToString())
    }
}
