package com.mindspark.compose.features.whiteboard

import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.model.Room
import com.mindspark.compose.features.whiteboard.logic.RoomBanner
import com.mindspark.compose.features.whiteboard.logic.RoomPermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomPermissionsTest {

    private val owner = UserDto(id = 1L, username = "ilyes", email = "ilyes@example.com")
    private val member = UserDto(id = 2L, username = "sarah", email = "sarah@example.com")

    @Test
    fun closedRoomIsReadOnlyWithClosedBanner() {
        val room = Room(
            id = "r1",
            name = "Sprint",
            invitationCode = "123",
            owner = owner,
            closed = true,
            offline = false
        )
        val permOwner = RoomPermissions(room, userId = 1L)
        assertFalse(permOwner.canEdit)
        assertTrue(permOwner.isOwner)
        assertEquals(RoomBanner.Closed, permOwner.banner)

        val permMember = RoomPermissions(room, userId = 2L)
        assertFalse(permMember.canEdit)
        assertFalse(permMember.isOwner)
        assertEquals(RoomBanner.Closed, permMember.banner)
    }

    @Test
    fun offlineRoomIsReadOnlyWithOfflineBanner_unlikeTheFlutterPlan() {
        val room = Room(
            id = "r1",
            name = "Sprint",
            invitationCode = "123",
            owner = owner,
            closed = false,
            offline = true
        )
        val perm = RoomPermissions(room, userId = 2L)
        assertFalse(perm.canEdit)
        assertEquals(RoomBanner.Offline, perm.banner)
    }

    @Test
    fun openAndOnlineRoomCanEditWithNoBanner() {
        val room = Room(
            id = "r1",
            name = "Sprint",
            invitationCode = "123",
            owner = owner,
            closed = false,
            offline = false
        )
        val perm = RoomPermissions(room, userId = 2L)
        assertTrue(perm.canEdit)
        assertEquals(RoomBanner.None, perm.banner)
    }

    @Test
    fun onlyOwnerCanManage() {
        val room = Room(
            id = "r1",
            name = "Sprint",
            invitationCode = "123",
            owner = owner,
            closed = false,
            offline = false
        )
        assertTrue(RoomPermissions(room, userId = 1L).isOwner)
        assertFalse(RoomPermissions(room, userId = 2L).isOwner)
    }
}
