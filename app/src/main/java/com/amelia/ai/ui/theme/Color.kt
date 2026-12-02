package com.amelia.ai.ui.theme

import androidx.compose.ui.graphics.Color

val AmeliaDarkBgTop = Color(0xFF0B0B12)
val AmeliaDarkBgBottom = Color(0xFF14101F)
val AmeliaDarkSurface = Color(0xFF1A1528)
val AmeliaDarkSurfaceElevated = Color(0xFF231D36)
val AmeliaDarkBorder = Color(0xFF33294D)
val AmeliaDarkTextPrimary = Color(0xFFFFFFFF)
val AmeliaDarkTextSecondary = Color(0xFFB8AFCF)

val AmeliaLightBgTop = Color(0xFFFFFFFF)
val AmeliaLightBgBottom = Color(0xFFF3F0F8)
val AmeliaLightSurface = Color(0xFFFFFFFF)
val AmeliaLightSurfaceElevated = Color(0xFFF8F5FC)
val AmeliaLightBorder = Color(0xFFE5DDF2)
val AmeliaLightTextPrimary = Color(0xFF161224)
val AmeliaLightTextSecondary = Color(0xFF5D5475)

val AmeliaPink = Color(0xFFF472B6)
val AmeliaPurple = Color(0xFFA855F7)
val AmeliaVioletGlow = Color(0xFFC084FC)
val AmeliaOnlineGreen = Color(0xFF34D399)
val AmeliaCallRed = Color(0xFFEF4444)
val AmeliaWarningAmber = Color(0xFFFBBF24)

enum class AmeliaAccentTheme(
    val id: String,
    val displayName: String,
    val primaryPink: Color,
    val secondaryPurple: Color,
    val glowColor: Color
) {
    ROSE_VIOLET(
        id = "rose_violet",
        displayName = "Amelia Pink & Purple",
        primaryPink = Color(0xFFF472B6),
        secondaryPurple = Color(0xFFA855F7),
        glowColor = Color(0xFFE879F9)
    ),
    ORCHID_BERRY(
        id = "orchid_berry",
        displayName = "Orchid Berry",
        primaryPink = Color(0xFFEC4899),
        secondaryPurple = Color(0xFF8B5CF6),
        glowColor = Color(0xFFD946EF)
    ),
    SUNSET_PLUM(
        id = "sunset_plum",
        displayName = "Coral Plum",
        primaryPink = Color(0xFFFB7185),
        secondaryPurple = Color(0xFFC084FC),
        glowColor = Color(0xFFF472B6)
    ),
    NEON_LILAC(
        id = "neon_lilac",
        displayName = "Cosmic Lilac",
        primaryPink = Color(0xFFE879F9),
        secondaryPurple = Color(0xFF7C3AED),
        glowColor = Color(0xFFA855F7)
    );

    companion object {
        fun fromId(id: String): AmeliaAccentTheme =
            entries.firstOrNull { it.id == id } ?: ROSE_VIOLET
    }
}
