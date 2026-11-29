package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.sessions.data.SessionApi
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.ExportFormat
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import com.mindspark.compose.features.whiteboard.ui.SavedSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SaveSnapshotTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeRoomRepository(private val closed: Boolean = false) : RoomRepository {
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String): Room =
            Room(id = id, name = "Sprint Retro", invitationCode = "ABC123", closed = closed)
        override suspend fun renameRoom(id: String, name: String): Room = throw NotImplementedError()
        override suspend fun joinByCode(code: String): Room = throw NotImplementedError()
        override suspend fun reopenRoom(id: String): Room = throw NotImplementedError()
        override suspend fun closeRoom(id: String): Room = throw NotImplementedError()
        override suspend fun openRoom(id: String): Room = throw NotImplementedError()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    private class FakeIdeaRepository : IdeaRepository {
        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> = emptyList()
        override suspend fun create(roomId: String, payload: IdeaPayload): Idea = throw NotImplementedError()
        override suspend fun update(id: String, payload: IdeaPayload): Idea = throw NotImplementedError()
        override suspend fun delete(id: String) {}
        override suspend fun vote(id: String): Idea = throw NotImplementedError()
        override suspend fun removeVote(id: String): Idea = throw NotImplementedError()
    }

    private class FakeCategoryRepository : CategoryRepository {
        override suspend fun list(roomId: String): List<Category> = emptyList()
        override suspend fun create(roomId: String, title: String): Category = throw NotImplementedError()
        override suspend fun rename(id: Long, title: String): Category = throw NotImplementedError()
        override suspend fun delete(id: Long) {}
    }

    private class FakeDrawingRepository : DrawingRepository {
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, request: DrawingRequest): DrawingDto = throw NotImplementedError()
        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float): DrawingDto = throw NotImplementedError()
        override suspend fun delete(roomId: String, id: String) {}
    }

    private class FakeSessionApi : SessionApi {
        var lastSaveRequest: CreateSnapshotRequest? = null
        var failSave: Boolean = false
        var failExport: Boolean = false
        var exportBytes: ByteArray = "col1,col2\n1,2\n".toByteArray()

        override suspend fun list(roomId: String?, q: String?): List<SessionSnapshotSummary> = emptyList()
        override suspend fun get(id: String): SessionSnapshotDetail = throw NotImplementedError()
        override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail {
            lastSaveRequest = request
            if (failSave) throw IOException("network error")
            return SessionSnapshotDetail(
                id = "snap-1",
                roomId = request.roomId,
                title = request.title ?: "Sprint Retro",
            )
        }
        override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)
        override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> = throw NotImplementedError()
        override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> {
            if (failExport) throw IOException("export error")
            return Response.success(exportBytes.toResponseBody("text/csv".toMediaType()))
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm(
        closed: Boolean = false,
        sessionApi: FakeSessionApi = FakeSessionApi(),
    ): RoomViewModel = RoomViewModel(
        roomId = "room-1",
        roomRepository = FakeRoomRepository(closed = closed),
        ideaRepository = FakeIdeaRepository(),
        categoryRepository = FakeCategoryRepository(),
        drawingRepository = FakeDrawingRepository(),
        sessionRepository = SessionRepository(sessionApi),
    )

    @Test
    fun blankTitleAndNotesAreSentAsAbsent() = runTest {
        val api = FakeSessionApi()
        val vm = buildVm(sessionApi = api)
        advanceUntilIdle()

        vm.saveSnapshot(title = "   ", notes = "", includeAi = false, aiSummaryText = "Summary")
        advanceUntilIdle()

        val req = api.lastSaveRequest!!
        assertEquals("room-1", req.roomId)
        assertNull(req.title)
        assertNull(req.notes)
        assertNull(req.aiSummary)
    }

    @Test
    fun includeAiControlsAiSummaryPayload() = runTest {
        val api = FakeSessionApi()
        val vm = buildVm(sessionApi = api)
        advanceUntilIdle()

        vm.saveSnapshot(title = "Retro", notes = "Good", includeAi = false, aiSummaryText = "AI summary")
        advanceUntilIdle()
        assertNull(api.lastSaveRequest?.aiSummary)

        vm.saveSnapshot(title = "Retro", notes = "Good", includeAi = true, aiSummaryText = "AI summary")
        advanceUntilIdle()
        assertEquals("AI summary", api.lastSaveRequest?.aiSummary)
    }

    @Test
    fun saveAndExportWorkWhenRoomIsClosed() = runTest {
        val api = FakeSessionApi()
        val vm = buildVm(closed = true, sessionApi = api)
        advanceUntilIdle()

        vm.saveSnapshot(title = "Closed Snap", notes = null, includeAi = true, aiSummaryText = "AI")
        advanceUntilIdle()
        assertEquals(SavedSnapshot(id = "snap-1", title = "Closed Snap"), vm.savedSnapshot.value)
        vm.savedShown()
        assertNull(vm.savedSnapshot.value)

        vm.exportLive(ExportFormat.csv)
        var attempts = 0
        while (vm.exportFile.value == null && attempts < 50) {
            advanceUntilIdle()
            if (vm.exportFile.value == null) Thread.sleep(10)
            attempts++
        }
        val exported = vm.exportFile.value!!
        assertArrayEquals(api.exportBytes, exported.bytes)
        vm.exportHandled()
        assertNull(vm.exportFile.value)
    }

    @Test
    fun saveFailureSetsMessage() = runTest {
        val api = FakeSessionApi().apply { failSave = true }
        val vm = buildVm(sessionApi = api)
        advanceUntilIdle()

        vm.saveSnapshot(title = "Retro", notes = null, includeAi = false, aiSummaryText = null)
        advanceUntilIdle()

        assertNull(vm.savedSnapshot.value)
        assertEquals("Failed to save session snapshot.", vm.message.value)
    }

    @Test
    fun exportFailureSetsMessage() = runTest {
        val api = FakeSessionApi().apply { failExport = true }
        val vm = buildVm(sessionApi = api)
        advanceUntilIdle()

        vm.exportLive(ExportFormat.md)
        advanceUntilIdle()

        assertNull(vm.exportFile.value)
        assertEquals("Failed to export room.", vm.message.value)
    }
}
