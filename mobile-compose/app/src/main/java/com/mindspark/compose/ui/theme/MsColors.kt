package com.mindspark.compose.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object MsColors {
    val Bg = Color(0xFF060A22)
    val CanvasBg = Color(0xFF080D2B)
    val CanvasDot = Color(0xFF1D2766)
    val Surface = Color(0xFF0D1438)
    val SurfaceRaised = Color(0xFF141D4F)
    val SurfaceFocus = Color(0xFF172159)
    val Scrim = Color(0xBF040718)

    val Primary = Color(0xFF6F82F2)
    val PrimaryHover = Color(0xFF8294F8)
    val PrimaryLight = Color(0xFFB4BEFF)

    val Gold = Color(0xFFFFC83D)
    val GoldHover = Color(0xFFFFE17D)

    val Coral = Color(0xFFFF9A8F)
    val CoralHover = Color(0xFFFFB0A7)

    val Violet = Color(0xFF8B5CF6)
    val Mint = Color(0xFF34D399)

    val Text = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFC5CEEE)
    val TextMuted = Color(0xFF9AA5CE)
    val TextSubtle = Color(0xFF6F7AA8)

    val Border = Color(0xFF27316E)
    val BorderSubtle = Color(0x8027316E)
    val BorderGlass = Color(0x38B4BEFF)
    val BorderGlassStrong = Color(0x6BB4BEFF)

    val Success = Color(0xFF10B981)
    val SuccessBg = Color(0x2410B981)
    val SuccessBorder = Color(0x6610B981)

    val Warning = Color(0xFFF59E0B)
    val WarningBg = Color(0x24F59E0B)
    val WarningBorder = Color(0x66F59E0B)

    val Error = Color(0xFFF43F5E)
    val ErrorBg = Color(0x24F43F5E)
    val ErrorBorder = Color(0x66F43F5E)

    val Info = Color(0xFF38BDF8)
    val InfoBg = Color(0x2438BDF8)
    val InfoBorder = Color(0x6638BDF8)

    val Disabled = Color(0xFF3A4582)

    val GlassBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xB8101842),
            Color(0x940A1030),
            Color(0xAD162056)
        )
    )

    val GlassHeavyBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xEB101842),
            Color(0xE00A1030),
            Color(0xEB162056)
        )
    )
}
