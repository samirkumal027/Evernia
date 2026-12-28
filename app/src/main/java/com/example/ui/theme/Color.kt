package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Surface Neutrals (Apple / Linear inspired)
val EverniaObsidian = Color(0xFF070C18)
val EverniaMidnight = Color(0xFF0C1426)
val EverniaSlateSurface = Color(0xFF131D33)
val EverniaSlateHigh = Color(0xFF1B2844)
val EverniaSlateBorder = Color(0xFF28385A)

val EverniaSnow = Color(0xFFF6F8FC)
val EverniaPureWhite = Color(0xFFFFFFFF)
val EverniaMistSurface = Color(0xFFEDF2F9)
val EverniaMistHigh = Color(0xFFE1E9F4)
val EverniaMistBorder = Color(0xFFCBD6E6)

val EverniaInk = Color(0xFF0D1528)
val EverniaInkMuted = Color(0xFF4B5B78)
val EverniaIce = Color(0xFFEAF1FC)
val EverniaIceMuted = Color(0xFF94A7C7)

// Custom Accent Palettes
enum class EverniaAccent(
    val key: String,
    val label: String,
    val primaryDark: Color,
    val primaryLight: Color,
    val secondaryDark: Color,
    val secondaryLight: Color,
    val containerDark: Color,
    val containerLight: Color,
) {
    AURORA(
        key = "aurora",
        label = "Aurora",
        primaryDark = Color(0xFF22D3EE),
        primaryLight = Color(0xFF0284C7),
        secondaryDark = Color(0xFF818CF8),
        secondaryLight = Color(0xFF4F46E5),
        containerDark = Color(0xFF0F354B),
        containerLight = Color(0xFFD6F1FF),
    ),
    INDIGO(
        key = "indigo",
        label = "Indigo",
        primaryDark = Color(0xFF818CF8),
        primaryLight = Color(0xFF4F46E5),
        secondaryDark = Color(0xFF38BDF8),
        secondaryLight = Color(0xFF0284C7),
        containerDark = Color(0xFF1F2759),
        containerLight = Color(0xFFE2E5FF),
    ),
    EMERALD(
        key = "emerald",
        label = "Emerald",
        primaryDark = Color(0xFF34D399),
        primaryLight = Color(0xFF059669),
        secondaryDark = Color(0xFF22D3EE),
        secondaryLight = Color(0xFF0E7490),
        containerDark = Color(0xFF0C3A2E),
        containerLight = Color(0xFFD1FAE5),
    ),
    AMBER(
        key = "amber",
        label = "Heritage",
        primaryDark = Color(0xFFFBBF24),
        primaryLight = Color(0xFFD97706),
        secondaryDark = Color(0xFFFB7185),
        secondaryLight = Color(0xFFE11D48),
        containerDark = Color(0xFF442B08),
        containerLight = Color(0xFFFEF3C7),
    );

    companion object {
        fun fromKey(key: String): EverniaAccent =
            entries.firstOrNull { it.key == key } ?: AURORA
    }
}

val EverniaSuccess = Color(0xFF10B981)
val EverniaWarning = Color(0xFFF59E0B)
val EverniaDanger = Color(0xFFEF4444)
