package com.mindspark.compose.ui

import androidx.compose.ui.graphics.Color
import com.mindspark.compose.ui.theme.DarkColorScheme
import com.mindspark.compose.ui.theme.MsColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ColorTokensTest {

    @Test
    fun msColors_matchesParityTokens() {
        assertEquals(Color(0xFF060A22), MsColors.Bg)
        assertEquals(Color(0xFF080D2B), MsColors.CanvasBg)
        assertEquals(Color(0xFF1D2766), MsColors.CanvasDot)
        assertEquals(Color(0xFF0D1438), MsColors.Surface)
        assertEquals(Color(0xFF141D4F), MsColors.SurfaceRaised)
        assertEquals(Color(0xFF172159), MsColors.SurfaceFocus)
        assertEquals(Color(0xBF040718), MsColors.Scrim)

        assertEquals(Color(0xFF6F82F2), MsColors.Primary)
        assertEquals(Color(0xFF8294F8), MsColors.PrimaryHover)
        assertEquals(Color(0xFFB4BEFF), MsColors.PrimaryLight)

        assertEquals(Color(0xFFFFC83D), MsColors.Gold)
        assertEquals(Color(0xFFFFE17D), MsColors.GoldHover)

        assertEquals(Color(0xFFFF9A8F), MsColors.Coral)
        assertEquals(Color(0xFFFFB0A7), MsColors.CoralHover)

        assertEquals(Color(0xFF8B5CF6), MsColors.Violet)
        assertEquals(Color(0xFF34D399), MsColors.Mint)

        assertEquals(Color(0xFFF4F6FF), MsColors.Text)
        assertEquals(Color(0xFFC5CEEE), MsColors.TextSecondary)
        assertEquals(Color(0xFF9AA5CE), MsColors.TextMuted)
        assertEquals(Color(0xFF6F7AA8), MsColors.TextSubtle)

        assertEquals(Color(0xFF27316E), MsColors.Border)
        assertEquals(Color(0x8027316E), MsColors.BorderSubtle)
        assertEquals(Color(0x38B4BEFF), MsColors.BorderGlass)
        assertEquals(Color(0x6BB4BEFF), MsColors.BorderGlassStrong)

        assertEquals(Color(0xFF10B981), MsColors.Success)
        assertEquals(Color(0xFFF59E0B), MsColors.Warning)
        assertEquals(Color(0xFFF43F5E), MsColors.Error)
        assertEquals(Color(0xFF38BDF8), MsColors.Info)

        assertEquals(Color(0xFF3A4582), MsColors.Disabled)

        assertNotNull(MsColors.GlassBrush)
        assertNotNull(MsColors.GlassHeavyBrush)
    }

    @Test
    fun darkColorScheme_mapsM3Roles() {
        assertEquals(MsColors.Primary, DarkColorScheme.primary)
        assertEquals(Color.White, DarkColorScheme.onPrimary)
        assertEquals(MsColors.SurfaceFocus, DarkColorScheme.primaryContainer)
        assertEquals(MsColors.PrimaryLight, DarkColorScheme.onPrimaryContainer)

        assertEquals(MsColors.Coral, DarkColorScheme.secondary)
        assertEquals(MsColors.Bg, DarkColorScheme.onSecondary)

        assertEquals(MsColors.Gold, DarkColorScheme.tertiary)
        assertEquals(MsColors.Bg, DarkColorScheme.onTertiary)

        assertEquals(MsColors.Bg, DarkColorScheme.background)
        assertEquals(MsColors.Text, DarkColorScheme.onBackground)

        assertEquals(MsColors.Surface, DarkColorScheme.surface)
        assertEquals(MsColors.Text, DarkColorScheme.onSurface)

        assertEquals(MsColors.SurfaceRaised, DarkColorScheme.surfaceVariant)
        assertEquals(MsColors.TextSecondary, DarkColorScheme.onSurfaceVariant)

        assertEquals(MsColors.Surface, DarkColorScheme.surfaceContainerLow)
        assertEquals(MsColors.SurfaceRaised, DarkColorScheme.surfaceContainerHigh)
        assertEquals(MsColors.SurfaceFocus, DarkColorScheme.surfaceContainerHighest)

        assertEquals(MsColors.Border, DarkColorScheme.outline)
        assertEquals(MsColors.BorderSubtle, DarkColorScheme.outlineVariant)

        assertEquals(MsColors.Error, DarkColorScheme.error)
        assertEquals(Color.White, DarkColorScheme.onError)
        assertEquals(MsColors.Scrim, DarkColorScheme.scrim)
    }
}
