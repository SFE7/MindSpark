package com.mindspark.compose.features.sessions.logic

import com.mindspark.compose.features.sessions.model.BackendRoomExportDto
import com.mindspark.compose.features.sessions.model.CategoryExportDto
import com.mindspark.compose.features.sessions.model.CommentExportDto
import com.mindspark.compose.features.sessions.model.IdeaExportDto
import com.mindspark.compose.features.sessions.model.ParticipantExportDto
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionReportTest {

    private fun sampleDetail(): SessionSnapshotDetail {
        val ideas = listOf(
            IdeaExportDto("i1", "Low", "t1", 1L, "Cat A", "Alice", null, 2, "2026-01-01T00:00:00Z", emptyList()),
            IdeaExportDto("i2", "Top1", "t2", 1L, "Cat A", "Bob", null, 10, "2026-01-01T00:00:00Z", listOf(
                CommentExportDto("c1", "Alice", "Nice!", null, "2026-01-01T00:01:00Z")
            )),
            IdeaExportDto("i3", "Top2", "t3", null, null, "Carol", null, 8, "2026-01-01T00:00:00Z", emptyList()),
            IdeaExportDto("i4", "Mid1", "t4", 2L, "Cat B", "Dave", null, 6, "2026-01-01T00:00:00Z", emptyList()),
            IdeaExportDto("i5", "Mid2", "t5", 2L, "Cat B", "Eve", null, 5, "2026-01-01T00:00:00Z", emptyList()),
            IdeaExportDto("i6", "Mid3", "t6", null, null, "Frank", null, 4, "2026-01-01T00:00:00Z", emptyList())
        )
        return SessionSnapshotDetail(
            id = "s1",
            roomId = "r1",
            roomName = "Room 1",
            invitationCode = "ABC123",
            title = "Retro",
            notes = "Notes",
            savedByUserId = "u1",
            savedByName = "Alice",
            ownerUserId = "u1",
            ideaCount = 6,
            categoryCount = 2,
            totalVotes = 35,
            participantCount = 2,
            createdAt = "2026-01-01T00:00:00Z",
            hasAiSummary = false,
            aiSummary = null,
            snapshotData = BackendRoomExportDto(
                roomId = "r1",
                roomName = "Room 1",
                invitationCode = "ABC123",
                closed = false,
                createdAt = "2026-01-01T00:00:00Z",
                ownerKeycloakId = "u1",
                ownerName = "Alice",
                participants = listOf(ParticipantExportDto("u1", "Alice", "OWNER")),
                categories = listOf(CategoryExportDto(1L, "Cat A", null), CategoryExportDto(2L, "Cat B", null)),
                ideas = ideas
            )
        )
    }

    @Test
    fun `topVotedIdeas returns top 5 sorted descending by voteCount`() {
        val top = SessionReport.topVotedIdeas(sampleDetail())
        assertEquals(5, top.size)
        assertEquals(listOf("i2", "i3", "i4", "i5", "i6"), top.map { it.id })
    }

    @Test
    fun `groupedCategories groups ideas by categoryId and preserves comments`() {
        val groups = SessionReport.groupedCategories(sampleDetail())
        assertEquals(2, groups.size)
        assertEquals("Cat A", groups[0].name)
        assertEquals(listOf("i1", "i2"), groups[0].ideas.map { it.id })
        assertEquals(1, groups[0].ideas[1].comments.size)
        assertEquals("Nice!", groups[0].ideas[1].comments[0].content)
    }

    @Test
    fun `uncategorizedIdeas returns ideas with null categoryId`() {
        val uncategorized = SessionReport.uncategorizedIdeas(sampleDetail())
        assertEquals(listOf("i3", "i6"), uncategorized.map { it.id })
    }
}
