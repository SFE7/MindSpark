package com.mindspark.compose.features.sessions.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class ContentDispositionTest {

    @Test
    fun `extracts RFC 5987 UTF-8 filename`() {
        val header = "attachment; filename*=UTF-8''caf%C3%A9.md"
        assertEquals("café.md", filenameFromContentDisposition(header, "fallback.md"))

        val spacesHeader = "attachment; filename*=UTF-8''report%202026.pdf"
        assertEquals("report 2026.pdf", filenameFromContentDisposition(spacesHeader, "fallback.pdf"))
    }

    @Test
    fun `extracts standard quoted filename`() {
        val header = "attachment; filename=\"a.csv\""
        assertEquals("a.csv", filenameFromContentDisposition(header, "fallback.csv"))
    }

    @Test
    fun `returns fallback when header is null`() {
        assertEquals("fallback.json", filenameFromContentDisposition(null, "fallback.json"))
    }

    @Test
    fun `sanitizeFilename strips path traversal and illegal chars`() {
        assertEquals("evil.md", sanitizeFilename("../../x/evil?.md", "export"))
        assertEquals("illegalname.txt", sanitizeFilename("illegal:name*<>.txt", "export"))
    }

    @Test
    fun `sanitizeFilename returns fallback for dot-dot or blank`() {
        assertEquals("export", sanitizeFilename("..", "export"))
        assertEquals("export", sanitizeFilename("", "export"))
        assertEquals("export", sanitizeFilename("   ...", "export"))
    }

    @Test
    fun `sanitizeFilename caps length at 100 chars`() {
        val longName = "a".repeat(150)
        val result = sanitizeFilename(longName, "export")
        assertEquals(100, result.length)
        assertEquals("a".repeat(100), result)
    }
}
