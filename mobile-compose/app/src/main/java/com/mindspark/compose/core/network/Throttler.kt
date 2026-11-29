package com.mindspark.compose.core.network

class Throttler(
    private val intervalMillis: Long,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private var lastEmitTime: Long = -1L

    fun shouldEmit(): Boolean {
        val currentTime = now()
        if (lastEmitTime == -1L || (currentTime - lastEmitTime) >= intervalMillis) {
            lastEmitTime = currentTime
            return true
        }
        return false
    }

    fun reset() {
        lastEmitTime = -1L
    }
}
