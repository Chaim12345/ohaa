package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = ClaudeClay,
    onPrimary = Color(0xFFFFF7EE),
    primaryContainer = Color(0xFF4A3226),
    onPrimaryContainer = Color(0xFFF6D9C8),
    secondary = OpenHandsSecondaryDark,
    onSecondary = ClaudeInkDark,
    tertiary = StatusReady,
    onTertiary = ClaudeBackgroundDark,
    background = ClaudeBackgroundDark,
    surface = ClaudeSurfaceDark,
    surfaceVariant = ClaudeSurfaceVariantDark,
    onBackground = ClaudeInkDark,
    onSurface = ClaudeInkDark,
    onSurfaceVariant = ClaudeMutedDark,
    outline = ClaudeBorderDark,
    outlineVariant = ClaudeBorderDark.copy(alpha = 0.6f),
    inverseSurface = ClaudeInkDark,
    inverseOnSurface = ClaudeBackgroundDark,
    error = StatusError,
    onError = Color(0xFFFFF7EE),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = ClaudeClay,
    onPrimary = Color(0xFFFFFDF9),
    primaryContainer = ClaudeClaySoft,
    onPrimaryContainer = Color(0xFF7A3B22),
    secondary = OpenHandsSecondaryLight,
    onSecondary = ClaudeInkLight,
    tertiary = StatusReady,
    onTertiary = Color(0xFFFFFDF9),
    background = ClaudeBackgroundLight,
    surface = ClaudeSurfaceLight,
    surfaceVariant = ClaudeSurfaceVariantLight,
    onBackground = ClaudeInkLight,
    onSurface = ClaudeInkLight,
    onSurfaceVariant = ClaudeMutedLight,
    outline = ClaudeBorderLight,
    outlineVariant = ClaudeBorderLight.copy(alpha = 0.7f),
    inverseSurface = Color(0xFF2B2823),
    inverseOnSurface = Color(0xFFFAF6EC),
    error = StatusError,
    onError = Color(0xFFFFFDF9),
  )

// Generously rounded geometry everywhere: Claude uses soft corners and pill controls.
val AppShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = AppShapes, content = content)
}
