package com.mindspark.compose.features.whiteboard.logic

import com.mindspark.compose.features.rooms.model.Room

enum class RoomBanner {
    None,
    Closed,
    Offline
}

class RoomPermissions(
    val room: Room,
    val userId: Long?
) {
    val canEdit: Boolean = !room.closed && !room.offline
    val isOwner: Boolean = userId != null && room.owner?.id == userId

    val banner: RoomBanner = when {
        room.closed -> RoomBanner.Closed
        room.offline -> RoomBanner.Offline
        else -> RoomBanner.None
    }
}
