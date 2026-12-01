package com.mindspark.compose.features.sessions

import com.mindspark.compose.features.sessions.data.SessionApi
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import com.mindspark.compose.features.sessions.ui.SessionDetailViewModel
import com.mindspark.compose.features.sessions.ui.SessionsUiState
import com.mindspark.compose.features.sessions.ui.SessionsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun summary(id: String) = SessionSnapshotSummary(
        id = id,
        roomId = "r1",
        roomName = "Room 1",
        invitationCode = "ABC123",
        title = "Title $id",
        notes = null,
        savedByUserId = "u1",
        savedByName = "Alice",
        ownerUserId = "u1",
        ideaCount = 1,
        categoryCount = 1,
        totalVotes = 1,
        participantCount = 1,
        createdAt = "2026-01-01T00:00:00Z",
        hasAiSummary = false
    )

    @Test
    fun `setQuery debounces 300ms and sends single request`() = runTest {
        val queries = mutableListOf<String?>()
        val api = object : SessionApi {
            override suspend fun list(roomId: String?, q: String?): List<SessionSnapshotSummary> {
                queries.add(q)
                return listOf(summary("s1"))
            }
            override suspend fun get(id: String): SessionSnapshotDetail = error("unused")
            override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = error("unused")
            override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)
            override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> = error("unused")
            override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> = error("unused")
        }
        val vm = SessionsViewModel(SessionRepository(api))
        advanceUntilIdle()
        queries.clear()

        vm.setQuery("a")
        advanceTimeBy(100)
        vm.setQuery("ab")
        advanceTimeBy(100)
        vm.setQuery("abc")
        advanceTimeBy(350)
        advanceUntilIdle()

        assertEquals(listOf("abc"), queries)
    }

    @Test
    fun `delete rolls back on 403 FORBIDDEN with permission message`() = runTest {
        val api = object : SessionApi {
            override suspend fun list(roomId: String?, q: String?) = listOf(summary("s1"))
            override suspend fun get(id: String): SessionSnapshotDetail = error("unused")
            override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = error("unused")
            override suspend fun delete(id: String): Response<Unit> =
                Response.error(403, "{}".toResponseBody("application/json".toMediaType()))
            override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> = error("unused")
            override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> = error("unused")
        }
        val vm = SessionsViewModel(SessionRepository(api))
        advanceUntilIdle()

        vm.delete("s1")
        advanceUntilIdle()

        val state = vm.uiState.value as SessionsUiState.Success
        assertEquals(1, state.snapshots.size)
        assertEquals("You do not have permission to delete this snapshot.", vm.actionError.value)
    }

    @Test
    fun `export hands over bytes and filename once`() = runTest {
        val api = object : SessionApi {
            override suspend fun list(roomId: String?, q: String?) = emptyList<SessionSnapshotSummary>()
            override suspend fun get(id: String) = SessionSnapshotDetail(
                id = id, roomId = "r1", roomName = "Room 1", invitationCode = "ABC123",
                title = "Title", notes = null, savedByUserId = "u1", savedByName = "Alice",
                ownerUserId = "u1", ideaCount = 0, categoryCount = 0, totalVotes = 0,
                participantCount = 0, createdAt = "2026-01-01T00:00:00Z", hasAiSummary = false,
                aiSummary = null,
                snapshotData = com.mindspark.compose.features.sessions.model.BackendRoomExportDto(
                    "r1", "Room 1", "ABC123", false, "2026-01-01T00:00:00Z", "u1", "Alice"
                )
            )
            override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = error("unused")
            override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)
            override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> =
                Response.success(
                    "data".toResponseBody("text/csv".toMediaType()),
                    okhttp3.Headers.headersOf("Content-Disposition", "attachment; filename=\"out.csv\"")
                )
            override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> = error("unused")
        }
        val vm = SessionDetailViewModel("s1", SessionRepository(api))
        vm.export(ExportFormat.csv)
        var exported = vm.exportedFile.value
        var attempts = 0
        while (exported == null && attempts < 50) {
            kotlinx.coroutines.delay(10)
            advanceUntilIdle()
            exported = vm.exportedFile.value
            attempts++
        }

        assertNotNull(exported)
        assertEquals("out.csv", exported?.filename)
        vm.exportHandled()
        assertNull(vm.exportedFile.value)
    }

    @Test
    fun `onScreenEntered skips first call after init and refreshes on return without Loading flicker`() = runTest {
        var listCalls = 0
        val api = object : SessionApi {
            override suspend fun list(roomId: String?, q: String?): List<SessionSnapshotSummary> {
                listCalls++
                return listOf(summary("s$listCalls"))
            }
            override suspend fun get(id: String): SessionSnapshotDetail = error("unused")
            override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = error("unused")
            override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)
            override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> = error("unused")
            override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> = error("unused")
        }
        val vm = SessionsViewModel(SessionRepository(api))
        advanceUntilIdle()
        assertEquals(1, listCalls)

        vm.onScreenEntered()
        advanceUntilIdle()
        assertEquals(1, listCalls)

        vm.onScreenEntered()
        // Should stay Success (not flicker to Loading) while refreshing
        assertEquals(true, vm.uiState.value is SessionsUiState.Success)
        advanceUntilIdle()
        assertEquals(2, listCalls)
    }
}
