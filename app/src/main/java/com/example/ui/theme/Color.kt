package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Obsidian & Neon Royale tokens
val ObsidianBg = Color(0xFF070812)
val ObsidianSurface = Color(0xFF101324)
val ObsidianSurfaceHigh = Color(0xFF181C33)
val ObsidianSurfaceHighest = Color(0xFF222745)
val NeonCyan = Color(0xFF00E5FF)
val NeonCyanDim = Color(0xFF0099B3)
val RoyalGold = Color(0xFFFFC857)
val ElectricViolet = Color(0xFF9D4EDD)
val NeonMagenta = Color(0xFFFF2E93)
val EmeraldWin = Color(0xFF10E59A)
val CrimsonError = Color(0xFFFF4D6D)
val TextPrimaryDark = Color(0xFFF3F6FF)
val TextSecondaryDark = Color(0xFF9DA7C7)
val BorderDark = Color(0xFF2A3154)

// Light Royale Porcelain tokens
val PorcelainBg = Color(0xFFF4F6FC)
val PorcelainSurface = Color(0xFFFFFFFF)
val PorcelainSurfaceHigh = Color(0xFFE9EEFA)
val PorcelainSurfaceHighest = Color(0xFFDCE3F5)
val DeepRoyalBlue = Color(0xFF0F4C81)
val DeepIndigo = Color(0xFF3E36B0)
val WarmGold = Color(0xFFB88300)
val TextPrimaryLight = Color(0xFF0E1324)
val TextSecondaryLight = Color(0xFF545F7D)
val BorderLight = Color(0xFFD4DCF0)

fun parseHexColor(hex: String, fallback: Color = NeonCyan): Color {
    val clean = hex.trim().removePrefix("#")
    if (clean.length != 6) return fallback
    return try {
        val value = clean.toLong(16)
        Color(0xFF000000L or value)
    } catch (_: NumberFormatException) {
        fallback
    }
}
