package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** User-selectable appearance. [SYSTEM] follows the device setting. */
enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** True when the app is currently rendering with the dark color scheme. */
val LocalAppIsDark = staticCompositionLocalOf { false }

/** Per-theme status colors so light mode gets AA-passing variants. */
object StatusColors {
  val working @Composable get() = if (LocalAppIsDark.current) StatusWorking else StatusWorkingLight
  val ready @Composable get() = if (LocalAppIsDark.current) StatusReady else StatusReadyLight
  val waiting @Composable get() = if (LocalAppIsDark.current) StatusWaiting else StatusWaitingLight
  val error @Composable get() = if (LocalAppIsDark.current) StatusError else StatusErrorLight
  val paused @Composable get() = if (LocalAppIsDark.current) StatusPaused else StatusPausedLight
}

private val DarkColorScheme =
  darkColorScheme(
    primary = ClaudeCoral,
    onPrimary = ClaudeNightCanvas,
    primaryContainer = ClaudeNightRaised,
    onPrimaryContainer = ClaudeNightInk,
    secondary = ClaudeClay,
    onSecondary = ClaudeNightCanvas,
    secondaryContainer = ClaudeNightRaised,
    onSecondaryContainer = ClaudeNightInk,
    tertiary = OpenHandsTertiaryDark,
    onTertiary = ClaudeNightCanvas,
    background = ClaudeNightCanvas,
    onBackground = ClaudeNightInk,
    surface = ClaudeNightSurface,
    onSurface = ClaudeNightInk,
    surfaceVariant = ClaudeNightRaised,
    onSurfaceVariant = ClaudeNightMuted,
    surfaceContainerLowest = ClaudeNightCanvas,
    surfaceContainerLow = ClaudeNightSurface,
    surfaceContainer = ClaudeNightSurface,
    surfaceContainerHigh = ClaudeNightRaised,
    surfaceContainerHighest = ClaudeNightRaised,
    outline = ClaudeNightBorder,
    outlineVariant = ClaudeNightBorder,
    error = StatusError,
    onError = ClaudeNightCanvas,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = ClaudeTerracotta,
    onPrimary = ClaudeIvory,
    primaryContainer = ClaudeClay,
    onPrimaryContainer = ClaudeInk,
    secondary = ClaudeCoral,
    onSecondary = ClaudeIvory,
    secondaryContainer = ClaudeCream,
    onSecondaryContainer = ClaudeInk,
    tertiary = OpenHandsTertiaryLight,
    onTertiary = ClaudeIvory,
    background = ClaudeParchment,
    onBackground = ClaudeInk,
    surface = ClaudeIvory,
    onSurface = ClaudeInk,
    surfaceVariant = ClaudeCream,
    onSurfaceVariant = ClaudeOlive,
    surfaceContainerLowest = ClaudeIvory,
    surfaceContainerLow = ClaudeIvory,
    surfaceContainer = ClaudeCream,
    surfaceContainerHigh = ClaudeCream,
    surfaceContainerHighest = ClaudeCream,
    outline = ClaudeHairline,
    outlineVariant = ClaudeHairline,
    error = StatusErrorLight,
    onError = ClaudeIvory,
  )

/** Hairline-friendly corners: 8dp is the default, pills use 24dp+. */
private val ClaudeShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  // Downloadable Google fonts (Source Serif 4 / Inter / JetBrains Mono) with a
  // graceful fall back to the platform families when the provider is missing.
  val fonts = rememberClaudeFontSet()
  CompositionLocalProvider(
      LocalAppIsDark provides darkTheme,
      LocalClaudeFonts provides fonts,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = claudeTypography(fonts),
      shapes = ClaudeShapes,
      content = content,
    )
  }
}

/** Resolves a user [ThemeMode] (including [ThemeMode.SYSTEM]) to a color scheme. */
@Composable
fun MyApplicationTheme(
  themeMode: ThemeMode,
  content: @Composable () -> Unit,
) {
  val dark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
  }
  MyApplicationTheme(darkTheme = dark, content = content)
}
