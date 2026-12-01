package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.DrawingRequest
import com.mindspark.compose.features.whiteboard.data.IdeaPayload
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.DrawingDto
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.features.whiteboard.ui.RoomUiState
import com.mindspark.compose.features.whiteboard.ui.RoomViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class IdeaActionsTest {

    private val testDispatcher = StandardTestDispatcher()

    private class TestRoomRepository : RoomRepository {
        var closed = false
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun createRoom(name: String): Room = throw NotImplementedError()
        override suspend fun getRoom(id: String): Room = Room(
            id = id,
            name = "Test Room",
            invitationCode = "CODE",
            owner = UserDto(id = 1L, username = "ilyes"),
            closed = closed
        )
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

    private class TestIdeaRepository : IdeaRepository {
        var lastUpdatedPayload: IdeaPayload? = null
        var lastUpdatedId: String? = null
        var searchQueries = mutableListOf<String>()
        var voteShouldFail = false
        var currentIdea = Idea(
            id = "i1",
            title = "Test Idea",
            x = 100.0,
            y = 100.0,
            voteCount = 0L,
            voted = false
        )

        override suspend fun list(roomId: String, categoryId: Long?, search: String, sortBy: String): List<Idea> {
            searchQueries.add(search)
            return listOf(currentIdea)
        }

        override suspend fun create(roomId: String, payload: IdeaPayload): Idea =
            Idea(id = "i2", title = payload.title, x = payload.x, y = payload.y)

        override suspend fun update(id: String, payload: IdeaPayload): Idea {
            lastUpdatedId = id
            lastUpdatedPayload = payload
            currentIdea = currentIdea.copy(
                title = payload.title,
                x = payload.x,
                y = payload.y,
                color = payload.color
            )
            return currentIdea
        }

        override suspend fun delete(id: String) {}

        override suspend fun vote(id: String): Idea {
            if (voteShouldFail) throw IOException("Vote failed")
            currentIdea = currentIdea.copy(voted = true, voteCount = currentIdea.voteCount + 1)
            return currentIdea
        }

        override suspend fun removeVote(id: String): Idea {
            if (voteShouldFail) throw IOException("Unvote failed")
            currentIdea = currentIdea.copy(voted = false, voteCount = currentIdea.voteCount - 1)
            return currentIdea
        }
    }

    private class TestCategoryRepository : CategoryRepository {
        val categories = mutableListOf(Category(id = 1L, title = "Cat 1"))
        override suspend fun list(roomId: String): List<Category> = categories.toList()
        override suspend fun create(roomId: String, title: String): Category {
            val cat = Category(id = 2L, title = title)
            categories.add(cat)
            return cat
        }
        override suspend fun rename(id: Long, title: String): Category = Category(id = id, title = title)
        override suspend fun delete(id: Long) { categories.removeAll { it.id == id } }
    }

    private class TestDrawingRepository : DrawingRepository {
        override suspend fun list(roomId: String): List<DrawingDto> = emptyList()
        override suspend fun create(roomId: String, request: DrawingRequest): DrawingDto = throw NotImplementedError()
        override suspend fun move(roomId: String, id: String, offsetX: Float, offsetY: Float): DrawingDto = throw NotImplementedError()
        override suspend fun delete(roomId: String, id: String) {}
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
    fun dropCallsUpdateOnceWithClampedPosition() = runTest {
        val ideaRepo = TestIdeaRepository()
        val viewModel = RoomViewModel(
            roomId = "r1",
            roomRepository = TestRoomRepository(),
            ideaRepository = ideaRepo,
            categoryRepository = TestCategoryRepository(),
            drawingRepository = TestDrawingRepository()
        )
        advanceUntilIdle()

        viewModel.onIdeaDrag("i1", 1200f, -1f)
        viewModel.onIdeaDrop("i1")
        advanceUntilIdle()

        assertEquals("i1", ideaRepo.lastUpdatedId)
        assertEquals(970.0, ideaRepo.lastUpdatedPayload?.x!!, 0.001)
        assertEquals(20.0, ideaRepo.lastUpdatedPayload?.y!!, 0.001)
    }

    @Test
    fun voteTogglesOptimisticallyAndRollsBackOnError() = runTest {
        val ideaRepo = TestIdeaRepository()
        val viewModel = RoomViewModel(
            roomId = "r1",
            roomRepository = TestRoomRepository(),
            ideaRepository = ideaRepo,
            categoryRepository = TestCategoryRepository(),
            drawingRepository = TestDrawingRepository()
        )
        advanceUntilIdle()

        // Vote successfully
        viewModel.toggleVote("i1")
        val readyBefore = viewModel.uiState.value as RoomUiState.Ready
        val ideaBefore = readyBefore.canvas.ideas.find { it.id == "i1" }!!
        assertTrue(ideaBefore.voted)
        assertEquals(1L, ideaBefore.voteCount)

        advanceUntilIdle()

        // Toggle vote with error -> should rollback
        ideaRepo.voteShouldFail = true
        viewModel.toggleVote("i1")
        advanceUntilIdle()

        val readyAfter = viewModel.uiState.value as RoomUiState.Ready
        val ideaAfter = readyAfter.canvas.ideas.find { it.id == "i1" }!!
        assertTrue(ideaAfter.voted) // rolled back to previous state
        assertEquals(1L, ideaAfter.voteCount)
    }

    @Test
    fun searchIsDebouncedAndSentAsQueryParam() = runTest {
        val ideaRepo = TestIdeaRepository()
        val viewModel = RoomViewModel(
            roomId = "r1",
            roomRepository = TestRoomRepository(),
            ideaRepository = ideaRepo,
            categoryRepository = TestCategoryRepository(),
            drawingRepository = TestDrawingRepository()
        )
        advanceUntilIdle()
        ideaRepo.searchQueries.clear()

        viewModel.setSearch("a")
        advanceTimeBy(100)
        viewModel.setSearch("ab")
        advanceTimeBy(100)
        viewModel.setSearch("abc")
        advanceTimeBy(350)
        advanceUntilIdle()

        assertEquals(1, ideaRepo.searchQueries.size)
        assertEquals("abc", ideaRepo.searchQueries[0])
    }

    @Test
    fun slowIdeaDragAccumulatesAndRollsBackWhenRoomClosesMidDrag() = runTest {
        val roomRepo = TestRoomRepository()
        val ideaRepo = TestIdeaRepository()
        val viewModel = RoomViewModel(
            roomId = "r1",
            roomRepository = roomRepo,
            ideaRepository = ideaRepo,
            categoryRepository = TestCategoryRepository(),
            drawingRepository = TestDrawingRepository()
        )
        advanceUntilIdle()

        // 3 slow 0.4f deltas -> 101.2, 101.2
        repeat(3) {
            viewModel.onIdeaDragDelta("i1", 0.4f, 0.4f)
        }
        val moved = (viewModel.uiState.value as RoomUiState.Ready).canvas.ideas.first { it.id == "i1" }
        assertEquals(101.2, moved.x!!, 0.001)
        assertEquals(101.2, moved.y!!, 0.001)

        // Room closes mid-drag -> pollOnce rolls back to pre-drag position (100.0, 100.0)
        roomRepo.closed = true
        viewModel.pollOnce()
        val rolledBack = (viewModel.uiState.value as RoomUiState.Ready).canvas.ideas.first { it.id == "i1" }
        assertEquals(100.0, rolledBack.x!!, 0.001)
        assertEquals(100.0, rolledBack.y!!, 0.001)
    }

    @Test
    fun createCategoryDeduplicatesWhenWsEventArrivesFirst() = runTest {
        val viewModel = RoomViewModel(
            roomId = "r1",
            roomRepository = TestRoomRepository(),
            ideaRepository = TestIdeaRepository(),
            categoryRepository = TestCategoryRepository(),
            drawingRepository = TestDrawingRepository()
        )
        advanceUntilIdle()

        // Simulate WS category-created arriving before HTTP response returns
        val cat = Category(id = 2L, title = "New Cat")
        viewModel.onRemoteEvent(com.mindspark.compose.features.whiteboard.model.RoomEvent.CategoryCreated(1L, cat))
        viewModel.createCategory("New Cat")
        advanceUntilIdle()

        val categories = (viewModel.uiState.value as RoomUiState.Ready).canvas.categories
        assertEquals(1, categories.count { it.id == 2L })
    }
}
