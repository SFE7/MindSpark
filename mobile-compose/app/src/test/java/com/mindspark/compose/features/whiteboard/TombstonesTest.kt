package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.features.whiteboard.logic.Tombstones
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TombstonesTest {

    @Test
    fun tombstoneExpiresAfter60Seconds_unmarkClearsItImmediately() {
        val tombstones = Tombstones()
        val t0 = 100000L

        tombstones.mark("d1", nowMillis = t0)
        assertTrue(tombstones.isDeleted("d1", nowMillis = t0))
        assertTrue(tombstones.isDeleted("d1", nowMillis = t0 + 59999L))
        assertFalse(tombstones.isDeleted("d1", nowMillis = t0 + 60000L))

        // Unmark clears it immediately
        tombstones.mark("d2", nowMillis = t0)
        assertTrue(tombstones.isDeleted("d2", nowMillis = t0 + 1000L))
        tombstones.unmark("d2")
        assertFalse(tombstones.isDeleted("d2", nowMillis = t0 + 1000L))
    }
}
