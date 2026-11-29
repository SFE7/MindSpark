package com.mindspark.compose.features.sessions.logic

import com.mindspark.compose.features.sessions.model.IdeaExportDto
import com.mindspark.compose.features.sessions.model.SessionSnapshotDetail

data class CategoryGroup(
    val id: Long,
    val name: String,
    val ideas: List<IdeaExportDto>
)

object SessionReport {

    fun topVotedIdeas(snapshot: SessionSnapshotDetail): List<IdeaExportDto> {
        return snapshot.snapshotData.ideas
            .sortedByDescending { it.voteCount }
            .take(5)
    }

    fun groupedCategories(snapshot: SessionSnapshotDetail): List<CategoryGroup> {
        val ideas = snapshot.snapshotData.ideas
        return snapshot.snapshotData.categories.map { cat ->
            CategoryGroup(
                id = cat.id,
                name = cat.name,
                ideas = ideas.filter { it.categoryId == cat.id }
            )
        }
    }

    fun uncategorizedIdeas(snapshot: SessionSnapshotDetail): List<IdeaExportDto> {
        return snapshot.snapshotData.ideas.filter { it.categoryId == null }
    }
}
