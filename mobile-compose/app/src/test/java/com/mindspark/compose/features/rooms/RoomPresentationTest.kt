package com.mindspark.compose.features.rooms

import com.mindspark.compose.core.network.UserDto
import com.mindspark.compose.features.rooms.logic.avatarBadges
import com.mindspark.compose.features.rooms.logic.roomIconIndex
import com.mindspark.compose.features.rooms.model.Room
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomPresentationTest {

    private fun room(
        name: String = "Sprint",
        ownerUsername: String? = null,
        memberCount: Int = 1
    ) = Room(
        id = "r1",
        name = name,
        invitationCode = "LD65SS",
        owner = ownerUsername?.let { UserDto(id = 1L, username = it, email = null) },
        memberCount = memberCount,
        member = true,
        closed = false,
        offline = false,
        createdAt = ""
    )

    @Test
    fun avatarBadges_ownerWithMultipleMembers() {
        assertEquals(listOf("AL", "+2"), avatarBadges(room(ownerUsername = "alice", memberCount = 3)))
    }

    @Test
    fun avatarBadges_noOwner_twoWordName() {
        assertEquals(listOf("PL", "+1"), avatarBadges(room(name = "Product launch", ownerUsername = null, memberCount = 2)))
    }

    @Test
    fun avatarBadges_noOwner_oneWordName() {
        assertEquals(listOf("SO"), avatarBadges(room(name = "Solo", ownerUsername = null, memberCount = 1)))
    }

    @Test
    fun avatarBadges_noOwner_noName() {
        assertEquals(listOf("MS"), avatarBadges(room(name = "   ", ownerUsername = null, memberCount = 1)))
    }

    @Test
    fun avatarBadges_memberCount1_noPlusN() {
        assertEquals(listOf("AL"), avatarBadges(room(ownerUsername = "alice", memberCount = 1)))
    }

    @Test
    fun roomIconIndex_cycles0To2() {
        assertEquals(0, roomIconIndex(0))
        assertEquals(1, roomIconIndex(1))
        assertEquals(2, roomIconIndex(2))
        assertEquals(0, roomIconIndex(3))
    }
}
