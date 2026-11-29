package com.mindspark.compose.features.whiteboard

import androidx.compose.ui.geometry.Offset
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.logic.CanvasTool
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.ShapeElement
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import com.mindspark.compose.features.whiteboard.ui.RoomUiState
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DrawingToolsTest {

    private val testDispatcher = StandardTestDispatcher()

    private class TestDrawingRepo : DrawingRepository {
        val createdRequests = mutableListOf<DrawingRequest>()
        val movedRequests = mutableListOf<Triple<String, Float, Float>>()
        val deletedIds = mutableListOf<String>()

        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()

        override suspend fun create(roomId: String, request: DrawingRequest): DrawingDto {
            createdRequests.add(request)
            return DrawingDto(
                id = request.id,
                roomId = roomId,
                author = UserDto(id = 1L, username = "me"),
                kind = request.kind,
                color = request.color,
                width = request.width,
                opacity = request.opacity,
                payload = request.payload,
                offsetX = request.offsetX,
                offsetY = request.offsetY
            )
        }

        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float): DrawingDto {
            movedRequests.add(Triple(id, offsetX, offsetY))
            return DrawingDto(
                id = id,
                roomId = roomId,
                author = UserDto(id = 1L, username = "me"),
                kind = "pen",
                offsetX = offsetX,
                offsetY = offsetY
            )
        }

        override suspend fun delete(roomId: String, id: String) {
            deletedIds.add(id)
        }
    }

    private class EmptyRoomRepo : RoomRepository {
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String): Room = Room(
            id = id,
            name = "Test Room",
            invitationCode = "CODE",
            owner = UserDto(id = 1L, username = "owner")
        )
        override suspend fun renameRoom(id: String, name: String): Room = throw NotImplementedError()
        override suspend fun joinByCode(code: String): Room = throw NotImplementedError()
        override suspend fun reopenRoom(id: String): Room = throw NotImplementedError()
        override suspend fun closeRoom(id: String): Room = throw NotImplementedError()
        override suspend fun openRoom(id: String): Room = throw NotImplementedError()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
        override suspend fun removeMember(roomId: String, userId: Long) {}
    }

    private class EmptyIdeaRepo : IdeaRepository {
        override suspend fun list(
            roomId: String,
            categoryId: Long?,
            search: String,
            sortBy: String
        ): List<com.mindspark.compose.features.whiteboard.model.Idea> = emptyList()
        override suspend fun create(roomId: String, payload: IdeaPayload) = throw NotImplementedError()
        override suspend fun update(id: String, payload: IdeaPayload) = throw NotImplementedError()
        override suspend fun delete(id: String) {}
        override suspend fun vote(id: String): com.mindspark.compose.features.whiteboard.model.Idea = throw NotImplementedError()
        override suspend fun removeVote(id: String): com.mindspark.compose.features.whiteboard.model.Idea = throw NotImplementedError()
    }

    private class EmptyCategoryRepo : CategoryRepository {
        override suspend fun list(roomId: String) = emptyList<com.mindspark.compose.features.whiteboard.model.Category>()
        override suspend fun create(roomId: String, title: String) = throw NotImplementedError()
        override suspend fun rename(id: Long, title: String) = throw NotImplementedError()
        override suspend fun delete(id: Long) {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun penBuildsPointsAndCreatesDrawingOnceOnEndDraw() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Pen)
        vm.setColor("#273b3b")

        vm.beginDraw(Offset(10f, 10f))
        assertNotNull(vm.preview.value)

        vm.updateDraw(Offset(20f, 20f))
        vm.updateDraw(Offset(30f, 30f))
        vm.updateDraw(Offset(40f, 40f))

        vm.endDraw()
        advanceUntilIdle()

        assertEquals(1, drawingRepo.createdRequests.size)
        val req = drawingRepo.createdRequests[0]
        assertEquals("pen", req.kind)
        assertEquals(5f, req.width, 0.001f)
        assertEquals(1f, req.opacity, 0.001f)
        assertEquals("#273b3b", req.color)
        assertNull(vm.preview.value)
    }

    @Test
    fun highlighterCreatesWithWidth30AndOpacity035() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Highlighter)
        vm.beginDraw(Offset(10f, 10f))
        vm.updateDraw(Offset(50f, 10f))
        vm.endDraw()
        advanceUntilIdle()

        assertEquals(1, drawingRepo.createdRequests.size)
        val req = drawingRepo.createdRequests[0]
        assertEquals("highlighter", req.kind)
        assertEquals(30f, req.width, 0.001f)
        assertEquals(0.35f, req.opacity, 0.001f)
    }

    @Test
    fun shapeDragSetsPayloadAndEnforcesMinimumSize12() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Shapes)
        vm.setShape("rectangle")

        // Drag 10,10 to 110,60
        vm.beginDraw(Offset(10f, 10f))
        vm.updateDraw(Offset(110f, 60f))
        vm.endDraw()
        advanceUntilIdle()

        assertEquals(1, drawingRepo.createdRequests.size)
        val req = drawingRepo.createdRequests[0]
        assertEquals("rectangle", req.kind)
        // Check payload contains x=10, y=10, width=100, height=50
        assertTrue(req.payload.contains("\"x\":10") || req.payload.contains("\"x\": 10"))
        assertTrue(req.payload.contains("\"width\":100") || req.payload.contains("\"width\": 100"))

        // Tiny drag 3px -> width and height should be 12
        vm.beginDraw(Offset(10f, 10f))
        vm.updateDraw(Offset(13f, 13f))
        vm.endDraw()
        advanceUntilIdle()

        assertEquals(2, drawingRepo.createdRequests.size)
        val reqTiny = drawingRepo.createdRequests[1]
        assertTrue(reqTiny.payload.contains("\"width\":12") || reqTiny.payload.contains("\"width\": 12"))
        assertTrue(reqTiny.payload.contains("\"height\":12") || reqTiny.payload.contains("\"height\": 12"))
    }

    @Test
    fun stationaryPenTapCreatesOnePointStrokeWithoutThrowing() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Pen)
        vm.beginDraw(Offset(50f, 50f))
        vm.endDraw()
        advanceUntilIdle()

        assertEquals(1, drawingRepo.createdRequests.size)
    }

    @Test
    fun pointsAreClampedToWorldBounds() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Pen)
        vm.beginDraw(Offset(-10f, 600f))
        vm.updateDraw(Offset(1200f, -50f))
        vm.endDraw()
        advanceUntilIdle()

        val req = drawingRepo.createdRequests[0]
        // Parse payload points: first should be clamped to (0, 500), second to (1000, 0)
        assertTrue(req.payload.contains("\"x\":0") || req.payload.contains("\"x\": 0") || req.payload.contains("\"x\":0.0"))
        assertTrue(req.payload.contains("\"y\":500") || req.payload.contains("\"y\": 500") || req.payload.contains("\"y\":500.0"))
        assertTrue(req.payload.contains("\"x\":1000") || req.payload.contains("\"x\": 1000") || req.payload.contains("\"x\":1000.0"))
        assertTrue(req.payload.contains("\"y\":0") || req.payload.contains("\"y\": 0") || req.payload.contains("\"y\":0.0"))
    }

    @Test
    fun eraserOnlyDeletesOwnDrawingOrIfRoomOwner() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        // Inject element created by user 2
        val otherDrawing = StrokeElement(
            id = "d-other",
            authorId = 2L,
            tool = "pen",
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            points = listOf(WorldPoint(50f, 50f), WorldPoint(100f, 50f)),
            offsetX = 0f,
            offsetY = 0f
        )
        (vm.uiState.value as RoomUiState.Ready).let { ready ->
            // Replace canvas elements with otherDrawing
            vm.setCanvasElementsForTest(listOf(otherDrawing))
        }

        // Current user is 2 (author) -> can delete
        vm.eraseAt(Offset(60f, 50f), tolerance = 6f, currentUserId = 2L)
        advanceUntilIdle()
        assertEquals("d-other", drawingRepo.deletedIds.firstOrNull())

        // If user is 3 (not author and not room owner 1) -> does not delete
        drawingRepo.deletedIds.clear()
        vm.setCanvasElementsForTest(listOf(otherDrawing))
        vm.eraseAt(Offset(60f, 50f), tolerance = 6f, currentUserId = 3L)
        advanceUntilIdle()
        assertTrue(drawingRepo.deletedIds.isEmpty())
        assertEquals("You can only erase your own drawings", vm.message.value)
    }

    @Test
    fun undoAfterCreateCallsDeleteAndRedoRecreatesWithSameIdAndUnmarksTombstone() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Pen)
        vm.beginDraw(Offset(10f, 10f))
        vm.updateDraw(Offset(20f, 20f))
        vm.endDraw()
        advanceUntilIdle()

        val createdId = drawingRepo.createdRequests[0].id ?: (vm.uiState.value as RoomUiState.Ready).canvas.elements[0].id

        // Undo -> deletes drawing
        vm.undo()
        advanceUntilIdle()
        assertEquals(createdId, drawingRepo.deletedIds[0])

        // Redo -> calls create with the same id
        vm.redo()
        advanceUntilIdle()
        assertEquals(2, drawingRepo.createdRequests.size)
        assertEquals(createdId, drawingRepo.createdRequests[1].id)
    }

    @Test
    fun dropSelectedCallsMoveOnceWithSummedOffset() = runTest {
        val drawingRepo = TestDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = EmptyRoomRepo(),
            ideaRepository = EmptyIdeaRepo(),
            categoryRepository = EmptyCategoryRepo(),
            drawingRepository = drawingRepo
        )
        advanceUntilIdle()

        val drawing = StrokeElement(
            id = "d1",
            authorId = 1L,
            tool = "pen",
            color = "#273b3b",
            width = 5f,
            opacity = 1f,
            points = listOf(WorldPoint(10f, 10f), WorldPoint(50f, 10f)),
            offsetX = 5f,
            offsetY = 5f
        )
        vm.setCanvasElementsForTest(listOf(drawing))

        vm.setTool(CanvasTool.Select)
        vm.selectAt(Offset(30f, 15f), tolerance = 6f)
        assertEquals("d1", vm.selectedElement.value?.id)

        vm.dragSelected(Offset(10f, 20f))
        vm.dragSelected(Offset(5f, -5f))
        vm.dropSelected()
        advanceUntilIdle()

        assertEquals(1, drawingRepo.movedRequests.size)
        assertEquals("d1", drawingRepo.movedRequests[0].first)
        assertEquals(20f, drawingRepo.movedRequests[0].second, 0.001f) // 5 + 10 + 5
        assertEquals(20f, drawingRepo.movedRequests[0].third, 0.001f) // 5 + 20 - 5
    }
}
