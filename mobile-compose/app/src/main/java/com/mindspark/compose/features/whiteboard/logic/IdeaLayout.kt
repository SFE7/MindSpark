package com.mindspark.compose.features.whiteboard.logic

import androidx.compose.ui.geometry.Offset

const val CARD_WIDTH = 220f
const val CARD_HEIGHT = 120f
const val IDEA_TITLE_MAX = 80
const val IDEA_DESCRIPTION_MAX = 280

fun validateIdeaInput(title: String, description: String): String? {
    val trimmedTitle = title.trim()
    if (trimmedTitle.isEmpty()) return "A title is required."
    if (trimmedTitle.length > IDEA_TITLE_MAX) return "Title must be at most $IDEA_TITLE_MAX characters."
    if (description.trim().length > IDEA_DESCRIPTION_MAX) return "Description must be at most $IDEA_DESCRIPTION_MAX characters."
    return null
}

fun ideaTopLeft(x: Float, y: Float): Offset = Offset(x - CARD_WIDTH / 2f, y - CARD_HEIGHT / 2f)

fun defaultIdeaCentre(index: Int): Offset {
    val col = index % 4
    val row = (index / 4) % 4
    val x = 150f + col * 220f
    val y = 80f + row * 120f
    return Offset(x, y)
}
