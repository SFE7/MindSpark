package com.mindspark.compose.features.rooms.logic

import com.mindspark.compose.features.rooms.model.Room
import java.util.Locale

fun avatarBadges(room: Room): List<String> {
    val ownerName = room.owner?.username?.trim().orEmpty()
    val primary = when {
        ownerName.isNotEmpty() -> ownerName.take(2).uppercase(Locale.ROOT)
        else -> {
            val words = room.name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            when {
                words.size >= 2 -> "${words[0][0]}${words[1][0]}".uppercase(Locale.ROOT)
                words.size == 1 -> words[0].take(2).uppercase(Locale.ROOT)
                else -> "MS"
            }
        }
    }
    return if (room.memberCount > 1) {
        listOf(primary, "+${room.memberCount - 1}")
    } else {
        listOf(primary)
    }
}

fun roomIconIndex(index: Int): Int = ((index % 3) + 3) % 3
