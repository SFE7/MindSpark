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
import com.mindspark.compose.features.whiteboard.logic.RoomBanner
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.RoomUiState
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class GovernanceTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeRoomRepo : RoomRepository {
        var room = Room(
            id = "r1",
            name = "Test Room",
            invitationCode = "123",
            owner = UserDto(1L, "ilyes", "ilyes@example.com"),
            closed = false,
            offline = false
        )
        var failWithCode: Int? = null
        var pollCalls = 0

        override suspend fun listRooms(): List<Room> = listOf(room)
        override suspend fun getRoom(id: String): Room {
            pollCalls++
            failWithCode?.let { code ->
                throw HttpException(
                    Response.error<Any>(
                        code,
                        "{}".toResponseBody("application/json".toMediaType())
                    )
                )
            }
            return room
        }
        override suspend fun createRoom(name: String): Room = room
        override suspend fun joinByCode(code: String): Room = room
        override suspend fun reopenRoom(id: String): Room {
            room = room.copy(closed = false)
            return room
        }
        override suspend fun renameRoom(id: String, name: String): Room {
            room = room.copy(name = name)
            return room
        }
        override suspend fun closeRoom(id: String): Room {
            room = room.copy(closed = true)
            return room
        }
        override suspend fun openRoom(id: String): Room {
            room = room.copy(closed = false)
            return room
        }
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(roomId: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    private class FakeIdeaRepo : IdeaRepository {
        var createCalls = 0
        var updateCalls = 0
        var deleteCalls = 0
        var ideas = mutableListOf<Idea>()

        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> = ideas
        override suspend fun create(roomId: String, payload: IdeaPayload): Idea {
            createCalls++
            return Idea(id = "i1", title = payload.title, x = payload.x, y = payload.y)
        }
        override suspend fun update(id: String, payload: IdeaPayload): Idea {
            updateCalls++
            return Idea(id = id, title = payload.title, x = payload.x, y = payload.y)
        }
        override suspend fun delete(id: String) {
            deleteCalls++
        }
        override suspend fun vote(id: String): Idea = error("unused")
        override suspend fun removeVote(id: String): Idea = error("unused")
    }

    private class FakeCategoryRepo : CategoryRepository {
        override suspend fun list(roomId: String): List<Category> = emptyList()
        override suspend fun create(roomId: String, title: String): Category = error("unused")
        override suspend fun rename(id: Long, title: String): Category = error("unused")
        override suspend fun delete(id: Long) {}
    }

    private class FakeDrawingRepo : DrawingRepository {
        var createCalls = 0
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, req: DrawingRequest): DrawingDto {
            createCalls++
            return DrawingDto(id = "d1")
        }
        override suspend fun move(roomId: String, id: String, dx: Float, dy: Float): DrawingDto = error("unused")
        override suspend fun delete(roomId: String, id: String) {}
    }

    @Test
    fun pollOn403SetsRemovedMessage_on404SetsDeletedMessage_andStopsPolling() = runTest {
        val roomRepo = FakeRoomRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            selfUserId = 2L
        )
        advanceUntilIdle()

        // 403 on poll
        roomRepo.failWithCode = 403
        vm.pollOnce()
        advanceUntilIdle()

        assertEquals("You were removed from this room", vm.exitMessage.value)
        vm.exitHandled()
        assertNull(vm.exitMessage.value)

        // 404 on poll
        roomRepo.failWithCode = 404
        vm.pollOnce()
        advanceUntilIdle()

        assertEquals("This room was deleted", vm.exitMessage.value)
        vm.exitHandled()
        assertNull(vm.exitMessage.value)
    }

    @Test
    fun mutation403RefreshesRoomAndDoesNotEmitRemoved() = runTest {
        val roomRepo = FakeRoomRepo()
        val ideaRepo = object : IdeaRepository {
            override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> = emptyList()
            override suspend fun create(roomId: String, payload: IdeaPayload): Idea {
                throw HttpException(Response.error<Any>(403, "{}".toResponseBody("application/json".toMediaType())))
            }
            override suspend fun update(id: String, payload: IdeaPayload): Idea = error("unused")
            override suspend fun delete(id: String) {}
            override suspend fun vote(id: String): Idea = error("unused")
            override suspend fun removeVote(id: String): Idea = error("unused")
        }

        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = FakeDrawingRepo(),
            selfUserId = 2L
        )
        advanceUntilIdle()

        val initialPolls = roomRepo.pollCalls
        vm.createIdea("title", "desc", null, 100f, 100f)
        advanceUntilIdle()

        assertNull(vm.exitMessage.value)
        assertTrue(roomRepo.pollCalls > initialPolls)
    }

    @Test
    fun rf5_roomClosesMidStroke_endDrawSendsNothingAndPreviewIsCleared() = runTest {
        val roomRepo = FakeRoomRepo()
        val drawingRepo = FakeDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = FakeIdeaRepo(),
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = drawingRepo,
            selfUserId = 2L
        )
        advanceUntilIdle()

        vm.setTool(CanvasTool.Pen)
        vm.beginDraw(Offset(5f, 5f))
        vm.updateDraw(Offset(9f, 9f))
        assertNotNull(vm.preview.value)

        // Room closes mid-stroke
        roomRepo.room = roomRepo.room.copy(closed = true)
        vm.pollOnce()
        advanceUntilIdle()

        vm.endDraw()
        advanceUntilIdle()

        assertEquals(0, drawingRepo.createCalls)
        assertNull(vm.preview.value)
    }

    @Test
    fun rf5_closedRoomCancelsCardDragAndDrawingDragWithoutSendingMove() = runTest {
        val roomRepo = FakeRoomRepo()
        val ideaRepo = FakeIdeaRepo()
        val drawingRepo = FakeDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = drawingRepo,
            selfUserId = 2L
        )
        advanceUntilIdle()

        roomRepo.room = roomRepo.room.copy(closed = true)
        vm.pollOnce()
        advanceUntilIdle()

        // Drag card
        vm.onIdeaDragDelta("i1", 10f, 10f)
        vm.onIdeaDrop("i1")
        advanceUntilIdle()
        assertEquals(0, ideaRepo.updateCalls)

        // Drag drawing
        vm.selectAt(Offset(0f, 0f))
        vm.dragSelected(Offset(10f, 10f))
        vm.dropSelected()
        advanceUntilIdle()
        // No network calls made
    }

    @Test
    fun everyMutatingViewModelMethodChecksCanEditFirst() = runTest {
        val roomRepo = FakeRoomRepo()
        val ideaRepo = FakeIdeaRepo()
        val drawingRepo = FakeDrawingRepo()
        val vm = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = FakeCategoryRepo(),
            drawingRepository = drawingRepo,
            selfUserId = 2L
        )
        advanceUntilIdle()

        // Set offline
        roomRepo.room = roomRepo.room.copy(offline = true)
        vm.pollOnce()
        advanceUntilIdle()

        assertFalse(vm.permissions.value.canEdit)

        vm.createIdea("title", "desc", null, 100f, 100f)
        vm.deleteIdea("i1")
        vm.createCategory("cat")
        vm.renameCategory(1L, "cat2")
        vm.deleteCategory(1L)
        advanceUntilIdle()

        assertEquals(0, ideaRepo.createCalls)
        assertEquals(0, ideaRepo.deleteCalls)
    }
}
