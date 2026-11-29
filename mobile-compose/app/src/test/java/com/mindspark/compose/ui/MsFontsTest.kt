package com.mindspark.compose.ui

import androidx.compose.ui.text.font.FontFamily
import com.mindspark.compose.ui.theme.MsFonts
import org.junit.Assert.assertEquals
import org.junit.Test

class MsFontsTest {

    @Test
    fun msFonts_definesSystemFamilies() {
        assertEquals(FontFamily.SansSerif, MsFonts.Display)
        assertEquals(FontFamily.SansSerif, MsFonts.Body)
        assertEquals(FontFamily.Monospace, MsFonts.Mono)
    }
}
