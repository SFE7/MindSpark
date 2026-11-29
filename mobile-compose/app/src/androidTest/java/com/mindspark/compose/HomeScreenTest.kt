package com.mindspark.compose

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.rooms.ui.HomeScreen
import com.mindspark.compose.features.rooms.ui.HomeViewModel
import com.mindspark.compose.ui.theme.MindSparkTheme
import kotlinx.coroutines.CompletableDeferred
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeRoomRepo(
        private val rooms: List<Room> = emptyList(),
        private val onCreate: suspend (String) -> Room = { name ->
            Room(id = "r-new", name = name, invitationCode = "NEW123", memberCount = 1)
        },
        private val onJoin: suspend (String) -> Room = { code ->
            Room(id = "r-join", name = "Joined", invitationCode = code, memberCount = 2)
        }
    ) : RoomRepository {
        override suspend fun listRooms(): List<Room> = rooms
        override suspend fun getRoom(id: String): Room = rooms.first()
        override suspend fun createRoom(name: String): Room = onCreate(name)
        override suspend fun renameRoom(id: String, name: String): Room = rooms.first()
        override suspend fun joinByCode(code: String): Room = onJoin(code)
        override suspend fun closeRoom(id: String): Room = rooms.first()
        override suspend fun reopenRoom(id: String): Room = rooms.first()
        override suspend fun openRoom(id: String): Room = rooms.first()
        override suspend fun leaveRoom(id: String) {}
        override suspend fun removeMember(id: String, memberId: Long) {}
        override suspend fun deleteRoom(id: String) {}
        override suspend fun sendHeartbeat(roomId: String, clientId: String) {}
        override suspend fun sendLeave(roomId: String, clientId: String) {}
    }

    @Test
    fun limitAlert_showsMessageAndUpgradeCallsOnUpgrade() {
        val repo = FakeRoomRepo(
            onCreate = {
                val body = """{"error":"ROOM_LIMIT_REACHED","current":3,"limit":3,"message":"Upgrade to Pro for unlimited rooms."}"""
                    .toResponseBody("application/json".toMediaType())
                throw HttpException(Response.error<Any>(403, body))
            }
        )
        val vm = HomeViewModel(repo)
        var upgraded = false

        composeRule.setContent {
            MindSparkTheme {
                HomeScreen(
                    viewModel = vm,
                    currentUserId = 1L,
                    onOpenRoom = {},
                    onSignOut = {},
                    onUpgrade = { upgraded = true }
                )
            }
        }

        composeRule.onNodeWithText("Room name (e.g. Sprint Retro)").performTextInput("Sprint")
        composeRule.onNodeWithText("Create Room").performClick()

        composeRule.onNodeWithText("Room limit reached (3/3 active rooms)").assertExists()
        composeRule.onNodeWithText("Upgrade Plan →").performClick()
        assertTrue(upgraded)
    }

    @Test
    fun otpField_acceptsPasteAndEnablesJoinButton() {
        val vm = HomeViewModel(FakeRoomRepo())
        composeRule.setContent {
            MindSparkTheme {
                HomeScreen(
                    viewModel = vm,
                    currentUserId = 1L,
                    onOpenRoom = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithText("Join Room").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Invitation code").performTextInput("ab-12 cd")
        composeRule.onNodeWithText("Join Room").assertIsEnabled()
    }

    @Test
    fun createAndJoinButtons_disabledWhileSubmitting() {
        val gate = CompletableDeferred<Room>()
        val vm = HomeViewModel(FakeRoomRepo(onCreate = { gate.await() }))
        composeRule.setContent {
            MindSparkTheme {
                HomeScreen(
                    viewModel = vm,
                    currentUserId = 1L,
                    onOpenRoom = {},
                    onSignOut = {}
                )
            }
        }

        composeRule.onNodeWithText("Room name (e.g. Sprint Retro)").performTextInput("Sprint")
        composeRule.onNodeWithContentDescription("Invitation code").performTextInput("LD65SS")
        composeRule.onNodeWithText("Create Room").performClick()

        composeRule.onNodeWithText("Create Room").assertIsNotEnabled()
        composeRule.onNodeWithText("Join Room").assertIsNotEnabled()

        gate.complete(
            Room(
                id = "r1",
                name = "Sprint",
                invitationCode = "LD65SS",
                owner = UserDto(1L, "alice", null),
                memberCount = 1
            )
        )
    }
}
