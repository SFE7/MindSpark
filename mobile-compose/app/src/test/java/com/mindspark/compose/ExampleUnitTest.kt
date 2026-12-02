package com.mindspark.compose

import com.mindspark.compose.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `routes room formats correctly`() {
        assertEquals("room/room-123", Routes.room("room-123"))
    }

    @Test
    fun `routes sessionDetail formats correctly`() {
        assertEquals("sessions/session-456", Routes.sessionDetail("session-456"))
    }

    @Test
    fun `route constants verify default values`() {
        assertEquals("login", Routes.LOGIN)
        assertEquals("home", Routes.HOME)
        assertEquals("room/{roomId}", Routes.ROOM)
        assertEquals("sessions", Routes.SESSIONS)
        assertEquals("sessions/{id}", Routes.SESSION_DETAIL)
        assertEquals("billing", Routes.BILLING)
    }
}
