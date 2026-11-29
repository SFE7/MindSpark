package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.whiteboard.model.DrawingElement

sealed interface DrawingCommand {
    fun inverse(): DrawingCommand

    data class CreateDrawing(val element: DrawingElement) : DrawingCommand {
        override fun inverse(): DrawingCommand = DeleteDrawing(element)
    }

    data class DeleteDrawing(val element: DrawingElement) : DrawingCommand {
        override fun inverse(): DrawingCommand = CreateDrawing(element)
    }
}

class UndoRedoStack {
    private val undoStack = mutableListOf<DrawingCommand>()
    private val redoStack = mutableListOf<DrawingCommand>()

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun push(command: DrawingCommand) {
        undoStack.add(command)
        redoStack.clear()
    }

    fun undo(): DrawingCommand? {
        if (undoStack.isEmpty()) return null
        val cmd = undoStack.removeAt(undoStack.size - 1)
        val inv = cmd.inverse()
        redoStack.add(cmd)
        return inv
    }

    fun redo(): DrawingCommand? {
        if (redoStack.isEmpty()) return null
        val cmd = redoStack.removeAt(redoStack.size - 1)
        undoStack.add(cmd)
        return cmd
    }
}
