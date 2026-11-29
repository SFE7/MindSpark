package com.mindspark.compose.features.rooms.logic

const val JOIN_CODE_LENGTH = 6

fun sanitizeJoinCode(raw: String): String {
    val sb = StringBuilder(JOIN_CODE_LENGTH)
    for (ch in raw) {
        if (ch.isLetterOrDigit()) {
            sb.append(ch.uppercaseChar())
            if (sb.length == JOIN_CODE_LENGTH) break
        }
    }
    return sb.toString()
}

fun isCompleteJoinCode(code: String): Boolean = code.length == JOIN_CODE_LENGTH
