package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Claude palette: a warm parchment canvas with charcoal ink and a terracotta
// accent. Depth comes from hairline borders, not shadows.
val ClaudeParchment = Color(0xFFF5F4ED)
val ClaudeIvory = Color(0xFFFAF9F5)
val ClaudeCream = Color(0xFFF0EEE6)
val ClaudeHairline = Color(0xFFE8E6DC)
val ClaudeInk = Color(0xFF141413)
val ClaudeOlive = Color(0xFF5E5D59)
val ClaudeStone = Color(0xFF87867F)
val ClaudeTerracotta = Color(0xFFC96442)
val ClaudeCoral = Color(0xFFD97757)
val ClaudeClay = Color(0xFFEBC9B7)

val ClaudeNightCanvas = Color(0xFF1F1E1D)
val ClaudeNightSurface = Color(0xFF262624)
val ClaudeNightRaised = Color(0xFF30302E)
val ClaudeNightBorder = Color(0xFF3E3D39)
val ClaudeNightInk = Color(0xFFF5F4ED)
val ClaudeNightMuted = Color(0xFFB4B1A6)

// Legacy names stay so older call sites keep compiling; the values now come
// from the Claude palette.
val OpenHandsBackgroundDark = ClaudeNightCanvas
val OpenHandsSurfaceDark = ClaudeNightSurface
val OpenHandsSurfaceVariantDark = ClaudeNightRaised
val OpenHandsBorderDark = ClaudeNightBorder
val OpenHandsPrimaryDark = ClaudeCoral
val OpenHandsSecondaryDark = ClaudeClay
val OpenHandsTertiaryDark = Color(0xFF9A9889)
val OpenHandsTextPrimaryDark = ClaudeNightInk
val OpenHandsTextSecondaryDark = ClaudeNightMuted
val OpenHandsTerminalBg = Color(0xFF141413)

val OpenHandsBackgroundLight = ClaudeParchment
val OpenHandsSurfaceLight = ClaudeIvory
val OpenHandsSurfaceVariantLight = ClaudeCream
val OpenHandsBorderLight = ClaudeHairline
val OpenHandsPrimaryLight = ClaudeTerracotta
val OpenHandsSecondaryLight = ClaudeCoral
val OpenHandsTertiaryLight = Color(0xFF6B6A5E)
val OpenHandsTextPrimaryLight = ClaudeInk
val OpenHandsTextSecondaryLight = ClaudeOlive

// Status colors: earthy and AA-safe on the parchment canvas.
val StatusWorking = ClaudeCoral
val StatusReady = Color(0xFF5DB872)
val StatusWaiting = Color(0xFFD4A017)
val StatusError = Color(0xFFE06C60)
val StatusPaused = Color(0xFF9A9889)

val StatusWorkingLight = ClaudeTerracotta
val StatusReadyLight = Color(0xFF2F7D4F)
val StatusWaitingLight = Color(0xFF8A6A00)
val StatusErrorLight = Color(0xFFB23B3B)
val StatusPausedLight = Color(0xFF6B6A5E)
