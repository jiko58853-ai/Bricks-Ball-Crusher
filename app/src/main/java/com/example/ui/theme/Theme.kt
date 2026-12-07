package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrismDarkColorScheme =
  darkColorScheme(
    primary = NeonCyan,
    onPrimary = SpaceVoid,
    primaryContainer = SpaceSurfaceElevated,
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = SpaceSurface,
    onSecondaryContainer = NeonMagenta,
    tertiary = NeonAmber,
    onTertiary = SpaceVoid,
    background = SpaceVoid,
    onBackground = TextPrimary,
    surface = SpaceNavy,
    onSurface = TextPrimary,
    surfaceVariant = SpaceSurface,
    onSurfaceVariant = TextSecondary,
    outline = SpaceBorder,
    error = NeonCoral,
    onError = TextPrimary,
  )

val PrismShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun PrismBreakerTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = PrismDarkColorScheme,
    typography = Typography,
    shapes = PrismShapes,
    content = content,
  )
}
