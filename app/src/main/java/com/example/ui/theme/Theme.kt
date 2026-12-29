package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SkyStackColorScheme =
  darkColorScheme(
    primary = AccentGlow,
    onPrimary = SkyNightTop,
    secondary = AccentCyan,
    onSecondary = SkyNightTop,
    tertiary = AccentCoral,
    background = SkyNightTop,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SkyNightMid,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceGlassBorder,
  )

private val SkyStackShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
  )

@Composable
fun SkyStackTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = SkyStackColorScheme,
    typography = SkyStackTypography,
    shapes = SkyStackShapes,
    content = content,
  )
}
