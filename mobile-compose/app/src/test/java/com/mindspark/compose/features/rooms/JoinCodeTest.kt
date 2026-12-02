package com.mindspark.compose.features.rooms

import com.mindspark.compose.features.rooms.logic.isCompleteJoinCode
import com.mindspark.compose.features.rooms.logic.sanitizeJoinCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinCodeTest {

    @Test
    fun sanitizeJoinCode_uppercasesStripsNonAlnumAndCapsAt6() {
        assertEquals("AB12CD", sanitizeJoinCode("ab-12 cd34"))
        assertEquals("LD65SS", sanitizeJoinCode("ld65ss"))
        assertEquals("", sanitizeJoinCode("---!!!"))
    }

    @Test
    fun sanitizeJoinCode_handlesWhitespaceSpecialCharsMixedCaseAndLengthLimits() {
        assertEquals("ABC123", sanitizeJoinCode("  a  b  c 1 2 3  "))
        assertEquals("ABC123", sanitizeJoinCode("@#%A%^B&*(C)123"))
        assertEquals("XYZ789", sanitizeJoinCode("xYz789"))
        assertEquals("123456", sanitizeJoinCode("123456789"))
    }

    @Test
    fun isCompleteJoinCode_requiresLength6() {
        assertTrue(isCompleteJoinCode("AB12CD"))
        assertFalse(isCompleteJoinCode("AB12C"))
        assertFalse(isCompleteJoinCode("AB12CD3"))
        assertFalse(isCompleteJoinCode(""))
    }
}
