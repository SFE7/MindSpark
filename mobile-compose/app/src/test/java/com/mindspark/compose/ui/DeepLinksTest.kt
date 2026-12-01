package com.mindspark.compose.ui

import com.mindspark.compose.ui.logic.routeForActionUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinksTest {

    @Test
    fun `maps room action url`() {
        assertEquals("room/abc-123", routeForActionUrl("/room/abc-123"))
    }

    @Test
    fun `maps billing action url`() {
        assertEquals("billing", routeForActionUrl("/billing"))
    }

    @Test
    fun `maps session detail action url`() {
        assertEquals("sessions/snap-42", routeForActionUrl("/sessions/snap-42"))
    }

    @Test
    fun `returns null for blank, unknown, or external urls`() {
        assertNull(routeForActionUrl(null))
        assertNull(routeForActionUrl(""))
        assertNull(routeForActionUrl("   "))
        assertNull(routeForActionUrl("/admin"))
        assertNull(routeForActionUrl("/unknown/123"))
        assertNull(routeForActionUrl("https://evil.example/room/1"))
        assertNull(routeForActionUrl("http://localhost/billing"))
        assertNull(routeForActionUrl("/room/"))
        assertNull(routeForActionUrl("/sessions/"))
    }
}
