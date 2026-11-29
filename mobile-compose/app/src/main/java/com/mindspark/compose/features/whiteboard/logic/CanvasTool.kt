package com.mindspark.compose.features.whiteboard.logic

enum class CanvasTool {
    Hand,
    Select,
    Pen,
    Highlighter,
    Shapes,
    Idea,
    Image,
    Eraser
}

fun toolUsesOneFingerPan(tool: CanvasTool): Boolean {
    return tool == CanvasTool.Hand
}

fun toolAllowsCardGestures(tool: CanvasTool): Boolean {
    return tool == CanvasTool.Hand || tool == CanvasTool.Select || tool == CanvasTool.Idea
}
