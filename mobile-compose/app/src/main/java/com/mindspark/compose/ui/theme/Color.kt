package com.mindspark.compose.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

val DarkColorScheme = darkColorScheme(
    primary = MsColors.Primary,
    onPrimary = Color.White,
    primaryContainer = MsColors.SurfaceFocus,
    onPrimaryContainer = MsColors.PrimaryLight,
    secondary = MsColors.Coral,
    onSecondary = MsColors.Bg,
    tertiary = MsColors.Gold,
    onTertiary = MsColors.Bg,
    background = MsColors.Bg,
    onBackground = MsColors.Text,
    surface = MsColors.Surface,
    onSurface = MsColors.Text,
    surfaceVariant = MsColors.SurfaceRaised,
    onSurfaceVariant = MsColors.TextSecondary,
    surfaceContainerLow = MsColors.Surface,
    surfaceContainerHigh = MsColors.SurfaceRaised,
    surfaceContainerHighest = MsColors.SurfaceFocus,
    outline = MsColors.Border,
    outlineVariant = MsColors.BorderSubtle,
    error = MsColors.Error,
    onError = Color.White,
    scrim = MsColors.Scrim
)
