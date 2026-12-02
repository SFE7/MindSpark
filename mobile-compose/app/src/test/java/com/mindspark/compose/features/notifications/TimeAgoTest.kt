package com.mindspark.compose.features.notifications

import com.mindspark.compose.features.notifications.logic.timeAgo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class TimeAgoTest {

    private val now = Instant.parse("2026-11-29T15:00:00Z").toEpochMilli()

    @Test
    fun `just now for less than 60 seconds`() {
        assertEquals("just now", timeAgo("2026-11-29T14:59:30Z", now))
        assertEquals("just now", timeAgo("2026-11-29T15:00:00Z", now))
    }

    @Test
    fun `boundary checks for 59s vs 60s`() {
        assertEquals("just now", timeAgo("2026-11-29T14:59:01Z", now)) // 59s ago
        assertEquals("1m ago", timeAgo("2026-11-29T14:59:00Z", now))    // 60s ago
    }

    @Test
    fun `boundary checks for 59m vs 60m`() {
        assertEquals("59m ago", timeAgo("2026-11-29T14:01:00Z", now)) // 59m ago
        assertEquals("1h ago", timeAgo("2026-11-29T14:00:00Z", now))  // 60m ago
    }

    @Test
    fun `boundary checks for 23h vs 24h`() {
        assertEquals("23h ago", timeAgo("2026-11-28T16:00:00Z", now)) // 23h ago
        assertEquals("1d ago", timeAgo("2026-11-28T15:00:00Z", now))  // 24h ago
    }

    @Test
    fun `future timestamp defaults to just now`() {
        assertEquals("just now", timeAgo("2026-11-29T15:05:00Z", now))
    }

    @Test
    fun `bad date returns empty string`() {
        assertEquals("", timeAgo("not-a-date", now))
        assertEquals("", timeAgo("2026-99-99T99:99:99Z", now))
        assertEquals("", timeAgo("", now))
    }
}
