package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.IDEA_DESCRIPTION_MAX
import com.mindspark.compose.features.whiteboard.logic.IDEA_TITLE_MAX
import com.mindspark.compose.features.whiteboard.logic.validateIdeaInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IdeaLimitsTest {

    @Test
    fun limitsMatchWebConstants() {
        assertEquals(80, IDEA_TITLE_MAX)
        assertEquals(280, IDEA_DESCRIPTION_MAX)
    }

    @Test
    fun blankTitleIsRejectedWithRequiredMessage() {
        assertEquals("A title is required.", validateIdeaInput("   ", "desc"))
    }

    @Test
    fun titleOver80CharsIsRejected() {
        assertNotNull(validateIdeaInput("a".repeat(81), ""))
    }

    @Test
    fun descriptionOver280CharsIsRejected() {
        assertNotNull(validateIdeaInput("Valid title", "b".repeat(281)))
    }

    @Test
    fun maxLengthTitleAndDescriptionAreAccepted() {
        assertNull(validateIdeaInput("a".repeat(80), "b".repeat(280)))
    }
}
