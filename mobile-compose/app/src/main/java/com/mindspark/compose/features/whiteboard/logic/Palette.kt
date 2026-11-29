package com.mindspark.compose.features.whiteboard.logic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.mindspark.compose.ui.theme.MsColors

data class PaletteColor(val name: String, val color: Color, val hex: String)

const val DEFAULT_DRAW_COLOR = "#E2E8F0"
const val DEFAULT_IDEA_COLOR = "#6F82F2"

private val MistColor = Color(0xFFE2E8F0)

val palette: List<PaletteColor> = listOf(
    PaletteColor("Mist", MistColor, "#E2E8F0"),
    PaletteColor("Periwinkle", Color(0xFF6F82F2), "#6F82F2"),
    PaletteColor("Coral", Color(0xFFFF9A8F), "#FF9A8F"),
    PaletteColor("Gold", Color(0xFFFFC83D), "#FFC83D"),
    PaletteColor("Mint", Color(0xFF34D399), "#34D399"),
    PaletteColor("Lilac", Color(0xFFA78BFA), "#A78BFA"),
)

fun renderColor(hex: String): String {
    return if (hex.equals("#273b3b", ignoreCase = true)) DEFAULT_DRAW_COLOR else hex
}

fun colorFromHex(hex: String): Color {
    return try {
        val clean = hex.trimStart('#')
        require(clean.length == 6 || clean.length == 8)
        val argb = java.lang.Long.parseLong(
            if (clean.length == 6) "ff$clean" else clean,
            16
        ).toInt()
        Color(argb)
    } catch (e: Exception) {
        MistColor
    }
}

fun ideaCardFill(ideaHex: String): Color {
    val base = colorFromHex(ideaHex.ifBlank { DEFAULT_IDEA_COLOR })
    return base.copy(alpha = 0.18f).compositeOver(MsColors.Surface)
}

fun ideaCardBorder(ideaHex: String): Color {
    val base = colorFromHex(ideaHex.ifBlank { DEFAULT_IDEA_COLOR })
    return base.copy(alpha = 0.70f)
}
