package com.mindspark.compose.features.sessions.logic

import java.net.URLDecoder

private val RFC5987_REGEX = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
private val STANDARD_FILENAME_REGEX = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
private val ILLEGAL_CHARS_REGEX = Regex("[:*?\"<>|\\p{Cntrl}]")

fun filenameFromContentDisposition(header: String?, fallback: String): String {
    if (header.isNullOrBlank()) return fallback
    val rfcMatch = RFC5987_REGEX.find(header)
    if (rfcMatch != null) {
        val encoded = rfcMatch.groupValues[1].trim()
        if (encoded.isNotEmpty()) {
            return try {
                URLDecoder.decode(encoded, "UTF-8")
            } catch (_: Exception) {
                encoded
            }
        }
    }
    val stdMatch = STANDARD_FILENAME_REGEX.find(header)
    if (stdMatch != null) {
        val name = stdMatch.groupValues[1].trim()
        if (name.isNotEmpty()) return name
    }
    return fallback
}

fun sanitizeFilename(name: String, fallback: String): String {
    val lastSegment = name.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = ILLEGAL_CHARS_REGEX.replace(lastSegment, "")
        .trim { it == '.' || it.isWhitespace() }
    if (cleaned.isEmpty()) return fallback
    return if (cleaned.length > 100) cleaned.substring(0, 100) else cleaned
}
