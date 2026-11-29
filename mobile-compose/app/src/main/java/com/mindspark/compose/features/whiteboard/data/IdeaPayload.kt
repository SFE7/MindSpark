package com.mindspark.compose.features.whiteboard.data

import com.mindspark.compose.features.whiteboard.logic.DEFAULT_IDEA_COLOR
import kotlinx.serialization.Serializable

@Serializable
data class IdeaPayload(
    val title: String = "",
    val description: String? = null,
    val text: String = title,
    val x: Double? = null,
    val y: Double? = null,
    val color: String = DEFAULT_IDEA_COLOR,
    val categoryId: Long? = null
)
