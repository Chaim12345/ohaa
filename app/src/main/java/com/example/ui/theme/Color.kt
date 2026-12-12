package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Claude (Anthropic) mobile palette: warm paper, clay accent, ink text.
// Light: cream background, white/beige surfaces. Dark: warm charcoal, never blue-black.

val ClaudeClay = Color(0xFFD97757)
val ClaudeClayPressed = Color(0xFFBC5A3C)
val ClaudeClaySoft = Color(0xFFF4E2D6)

val ClaudeBackgroundLight = Color(0xFFFAF9F5)
val ClaudeSurfaceLight = Color(0xFFFFFFFF)
val ClaudeSurfaceVariantLight = Color(0xFFF0EEE6)
val ClaudeBorderLight = Color(0xFFE4DFD1)
val ClaudeInkLight = Color(0xFF23201B)
val ClaudeMutedLight = Color(0xFF716C60)

val ClaudeBackgroundDark = Color(0xFF211F1D)
val ClaudeSurfaceDark = Color(0xFF2C2A27)
val ClaudeSurfaceVariantDark = Color(0xFF38352F)
val ClaudeBorderDark = Color(0xFF4A463E)
val ClaudeInkDark = Color(0xFFF4F0E6)
val ClaudeMutedDark = Color(0xFFAAA296)

// Code blocks stay dark warm charcoal in both themes (like Claude).
val ClaudeCodeBg = Color(0xFF211F1C)
val ClaudeCodeHeaderBg = Color(0xFF2E2B27)
val ClaudeCodeText = Color(0xFFEDE6D6)
val ClaudeCodeMuted = Color(0xFFA39C8D)

// Status colors, warmed to match the clay/olive paper palette.
val StatusWorking = Color(0xFFD97757)
val StatusReady = Color(0xFF6B9A5B)
val StatusWaiting = Color(0xFFB98A2F)
val StatusError = Color(0xFFBF4A3E)
val StatusPaused = Color(0xFF8A8578)

// Legacy OpenHands_* names kept as aliases so existing references keep compiling;
// they now point at the Claude palette instead of the old GitHub-blue one.
val OpenHandsBackgroundDark = ClaudeBackgroundDark
val OpenHandsSurfaceDark = ClaudeSurfaceDark
val OpenHandsSurfaceVariantDark = ClaudeSurfaceVariantDark
val OpenHandsBorderDark = ClaudeBorderDark
val OpenHandsPrimaryDark = ClaudeClay
val OpenHandsSecondaryDark = Color(0xFF9C8A6D)
val OpenHandsTertiaryDark = StatusReady
val OpenHandsTextPrimaryDark = ClaudeInkDark
val OpenHandsTextSecondaryDark = ClaudeMutedDark
val OpenHandsTerminalBg = ClaudeCodeBg

val OpenHandsBackgroundLight = ClaudeBackgroundLight
val OpenHandsSurfaceLight = ClaudeSurfaceLight
val OpenHandsSurfaceVariantLight = ClaudeSurfaceVariantLight
val OpenHandsBorderLight = ClaudeBorderLight
val OpenHandsPrimaryLight = ClaudeClay
val OpenHandsSecondaryLight = Color(0xFF9C8A6D)
val OpenHandsTertiaryLight = StatusReady
val OpenHandsTextPrimaryLight = ClaudeInkLight
val OpenHandsTextSecondaryLight = ClaudeMutedLight
