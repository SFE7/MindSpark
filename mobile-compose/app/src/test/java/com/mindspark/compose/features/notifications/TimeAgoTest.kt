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
    fun `minutes ago`() {
        assertEquals("1m ago", timeAgo("2026-11-29T14:59:00Z", now))
        assertEquals("45m ago", timeAgo("2026-11-29T14:15:00Z", now))
    }

    @Test
    fun `hours ago`() {
        assertEquals("1h ago", timeAgo("2026-11-29T14:00:00Z", now))
        assertEquals("5h ago", timeAgo("2026-11-29T10:00:00Z", now))
    }

    @Test
    fun `days ago`() {
        assertEquals("1d ago", timeAgo("2026-11-28T15:00:00Z", now))
        assertEquals("3d ago", timeAgo("2026-11-26T15:00:00Z", now))
    }

    @Test
    fun `bad date returns empty string`() {
        assertEquals("", timeAgo("not-a-date", now))
        assertEquals("", timeAgo("", now))
    }
}
