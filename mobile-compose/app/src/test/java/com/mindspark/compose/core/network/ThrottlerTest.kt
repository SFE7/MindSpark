package com.mindspark.compose.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrottlerTest {

    @Test
    fun throttlerEmitsAtZero_blocksAtThirty_emitsAtFifty() {
        var currentTime = 0L
        val throttler = Throttler(intervalMillis = 50L) { currentTime }

        // At t = 0: should emit
        assertTrue(throttler.shouldEmit())

        // At t = 30: should NOT emit
        currentTime = 30L
        assertFalse(throttler.shouldEmit())

        // At t = 50: should emit
        currentTime = 50L
        assertTrue(throttler.shouldEmit())

        // At t = 60: should NOT emit
        currentTime = 60L
        assertFalse(throttler.shouldEmit())

        // At t = 100: should emit
        currentTime = 100L
        assertTrue(throttler.shouldEmit())
    }
}
