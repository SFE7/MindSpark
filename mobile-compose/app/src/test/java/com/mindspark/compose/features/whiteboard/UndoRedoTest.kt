package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.DrawingCommand
import com.mindspark.compose.features.whiteboard.logic.UndoRedoStack
import com.mindspark.compose.features.whiteboard.model.StrokeElement
import com.mindspark.compose.features.whiteboard.model.WorldPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoRedoTest {

    private fun sampleElement(id: String) = StrokeElement(
        id = id,
        authorId = 1L,
        tool = "pen",
        color = "#273b3b",
        width = 5f,
        opacity = 1f,
        points = listOf(WorldPoint(0f, 0f)),
        offsetX = 0f,
        offsetY = 0f
    )

    @Test
    fun undoOfCreateIsDeleteOfSameElement_pushClearsRedo() {
        val stack = UndoRedoStack()
        val e1 = sampleElement("e1")
        val e2 = sampleElement("e2")

        stack.push(DrawingCommand.CreateDrawing(e1))
        assertTrue(stack.canUndo)
        assertFalse(stack.canRedo)

        val inverse = stack.undo()
        assertTrue(inverse is DrawingCommand.DeleteDrawing)
        assertEquals("e1", (inverse as DrawingCommand.DeleteDrawing).element.id)
        assertFalse(stack.canUndo)
        assertTrue(stack.canRedo)

        // Redo restores create
        val redoCmd = stack.redo()
        assertTrue(redoCmd is DrawingCommand.CreateDrawing)
        assertEquals("e1", (redoCmd as DrawingCommand.CreateDrawing).element.id)
        assertTrue(stack.canUndo)
        assertFalse(stack.canRedo)

        // Undo then push new element clears redo
        stack.undo()
        assertTrue(stack.canRedo)
        stack.push(DrawingCommand.CreateDrawing(e2))
        assertFalse(stack.canRedo)
    }

    @Test
    fun canUndoFalseWhenEmpty_undoThenRedoRestoresOriginal() {
        val stack = UndoRedoStack()
        assertFalse(stack.canUndo)
        assertFalse(stack.canRedo)
        assertNull(stack.undo())
        assertNull(stack.redo())

        val e = sampleElement("e1")
        stack.push(DrawingCommand.CreateDrawing(e))
        assertEquals(e, (stack.undo() as DrawingCommand.DeleteDrawing).element)
        assertEquals(e, (stack.redo() as DrawingCommand.CreateDrawing).element)
    }
}
