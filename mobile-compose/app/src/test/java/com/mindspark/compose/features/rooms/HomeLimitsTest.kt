package com.mindspark.compose.features.rooms

import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.rooms.ui.HomeUiState
import com.mindspark.compose.features.rooms.ui.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class HomeLimitsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun http403(json: String): HttpException {
        val body = json.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(403, body))
    }

    private class FakeLimitRepo(
        var onCreate: suspend (String) -> Room = { throw IllegalStateException("unused") },
        var onJoin: suspend (String) -> Room = { throw IllegalStateException("unused") }
    ) : RoomRepository {
        override suspend fun listRooms(): List<Room> = emptyList()
        override suspend fun getRoom(id: String): Room = throw IllegalStateException("unused")
        override suspend fun createRoom(name: String): Room = onCreate(name)
        override suspend fun renameRoom(id: String, name: String): Room = throw IllegalStateException("unused")
        override suspend fun joinByCode(code: String): Room = onJoin(code)
        override suspend fun closeRoom(id: String): Room = throw IllegalStateException("unused")
        override suspend fun reopenRoom(id: String): Room = throw IllegalStateException("unused")
        override suspend fun openRoom(id: String): Room = throw IllegalStateException("unused")
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    @Test
    fun create_roomLimitReached_setsLimitAlertAndKeepsMessageNull() = runTest {
        val repo = FakeLimitRepo(
            onCreate = {
                throw http403("""{"error":"ROOM_LIMIT_REACHED","current":3,"limit":3,"message":"Room limit reached (3/3 active rooms)."}""")
            }
        )
        val vm = HomeViewModel(repo)
        advanceUntilIdle()

        vm.create("New Room")
        advanceUntilIdle()

        val alert = vm.limitAlert.value
        assertNotNull(alert)
        assertEquals(3, alert?.current)
        assertEquals(3, alert?.limit)
        assertEquals("Room limit reached (3/3 active rooms).", alert?.message)
        assertNull(vm.message.value)
        assertTrue((vm.uiState.value as HomeUiState.Success).rooms.isEmpty())
    }

    @Test
    fun join_participantLimitReached_setsMessageWithLimit() = runTest {
        val repo = FakeLimitRepo(
            onJoin = {
                throw http403("""{"error":"PARTICIPANT_LIMIT_REACHED","current":5,"limit":5,"message":"This room has reached its host's participant limit (5/5)."}""")
            }
        )
        val vm = HomeViewModel(repo)
        advanceUntilIdle()

        vm.join("LD65SS")
        advanceUntilIdle()

        assertEquals("This room has reached its host's participant limit (5/5).", vm.message.value)
        assertNull(vm.limitAlert.value)
    }

    @Test
    fun create_plain403_setsGenericMessageNotLimitAlert() = runTest {
        val repo = FakeLimitRepo(
            onCreate = {
                throw http403("""{"status":403,"error":"Forbidden"}""")
            }
        )
        val vm = HomeViewModel(repo)
        advanceUntilIdle()

        vm.create("New Room")
        advanceUntilIdle()

        assertNull(vm.limitAlert.value)
        assertNotNull(vm.message.value)
    }
}
