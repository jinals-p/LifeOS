package com.lifeos.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Sage,
    onPrimary = Color.White,
    primaryContainer = SageContainer,
    onPrimaryContainer = Ink,
    secondary = Terracotta,
    background = CanvasLight,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = Muted,
)

private val DarkColors = darkColorScheme(
    primary = SageDark,
    onPrimary = CanvasDark,
    primaryContainer = Color(0xFF34483F),
    onPrimaryContainer = Color(0xFFE1EEE6),
    secondary = Color(0xFFE0A18A),
    background = CanvasDark,
    surface = SurfaceDark,
    onSurface = Color(0xFFE8EEE9),
    onSurfaceVariant = Color(0xFFAAB6AE),
)

@Composable
fun LifeOsTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = LifeOsTypography,
        shapes = LifeOsShapes,
        content = content,
    )
}
