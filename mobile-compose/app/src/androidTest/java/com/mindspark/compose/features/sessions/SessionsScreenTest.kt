package com.mindspark.compose.features.sessions

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mindspark.compose.features.sessions.data.SessionApi
import com.mindspark.compose.features.sessions.data.SessionRepository
import com.mindspark.compose.features.sessions.model.CreateSnapshotRequest
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import com.mindspark.compose.features.sessions.model.SessionSnapshotSummary
import com.mindspark.compose.features.sessions.ui.SessionsScreen
import com.mindspark.compose.features.sessions.ui.SessionsViewModel
import com.mindspark.compose.ui.theme.MindSparkTheme
import okhttp3.ResponseBody
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

class SessionsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun displaysSavedSessionCardAndOpenReportButton() {
        val fakeApi = object : SessionApi {
            override suspend fun list(roomId: String?, q: String?) = listOf(
                SessionSnapshotSummary(
                    id = "s1",
                    roomId = "r1",
                    roomName = "Sprint Retro",
                    invitationCode = "ABC123",
                    title = "Q4 Planning",
                    notes = "Key takeaways",
                    savedByUserId = "u1",
                    savedByName = "Alice",
                    ownerUserId = "u1",
                    ideaCount = 5,
                    categoryCount = 2,
                    totalVotes = 12,
                    participantCount = 3,
                    createdAt = "2026-11-29T10:00:00Z",
                    hasAiSummary = true
                )
            )
            override suspend fun get(id: String): SessionSnapshotDetail = error("unused")
            override suspend fun save(request: CreateSnapshotRequest): SessionSnapshotDetail = error("unused")
            override suspend fun delete(id: String): Response<Unit> = Response.success(Unit)
            override suspend fun exportSnapshot(id: String, format: String): Response<ResponseBody> = error("unused")
            override suspend fun exportLiveRoom(roomId: String, format: String): Response<ResponseBody> = error("unused")
        }
        val vm = SessionsViewModel(SessionRepository(fakeApi))

        composeRule.setContent {
            MindSparkTheme {
                SessionsScreen(viewModel = vm, onOpenReport = {})
            }
        }

        composeRule.onNodeWithText("Q4 Planning").assertIsDisplayed()
        composeRule.onNodeWithText("Open report").assertIsDisplayed()
    }
}
