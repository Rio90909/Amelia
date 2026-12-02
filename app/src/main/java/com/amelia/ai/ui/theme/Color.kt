package com.amelia.ai.ui.theme

import androidx.compose.ui.graphics.Color

// Finalized Dark Theme (Design 1): deep purple-black background, crisp white text
val AmeliaDarkBgTop = Color(0xFF0B0B12)
val AmeliaDarkBgBottom = Color(0xFF14101F)
val AmeliaDarkSurface = Color(0xFF1A1528)
val AmeliaDarkSurfaceElevated = Color(0xFF231D36)
val AmeliaDarkBorder = Color(0xFF352B52)
val AmeliaDarkTextPrimary = Color(0xFFFFFFFF)
val AmeliaDarkTextSecondary = Color(0xFFC2B9DA)

// Finalized Light Theme (Design 2) with strengthened high contrast (never washed out)
val AmeliaLightBgTop = Color(0xFFFDFBFF)
val AmeliaLightBgBottom = Color(0xFFEDE7F8)
val AmeliaLightSurface = Color(0xFFFFFFFF)
val AmeliaLightSurfaceElevated = Color(0xFFF3EEFC)
val AmeliaLightBorder = Color(0xFFC7BAE3)
val AmeliaLightTextPrimary = Color(0xFF110B1F)
val AmeliaLightTextSecondary = Color(0xFF42385C)

val AmeliaPink = Color(0xFFF472B6)
val AmeliaPurple = Color(0xFFA855F7)
val AmeliaVioletGlow = Color(0xFFC084FC)
val AmeliaOnlineGreen = Color(0xFF10B981)
val AmeliaCallRed = Color(0xFFEF4444)
val AmeliaWarningAmber = Color(0xFFD97706)

enum class AmeliaAccentTheme(
    val id: String,
    val displayName: String,
    val primaryPink: Color,
    val secondaryPurple: Color,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val glowColor: Color
) {
    AMELIA_PINK(
        id = "amelia_pink",
        displayName = "Amelia Pink",
        primaryPink = Color(0xFFF472B6),
        secondaryPurple = Color(0xFFA855F7),
        lightPrimary = Color(0xFFDB2777),
        lightSecondary = Color(0xFF7E22CE),
        glowColor = Color(0xFFE879F9)
    ),
    ORCHID_BERRY(
        id = "orchid_berry",
        displayName = "Orchid Berry",
        primaryPink = Color(0xFFEC4899),
        secondaryPurple = Color(0xFF8B5CF6),
        lightPrimary = Color(0xFFBE185D),
        lightSecondary = Color(0xFF6D28D9),
        glowColor = Color(0xFFD946EF)
    ),
    SUNSET_CORAL(
        id = "sunset_coral",
        displayName = "Sunset Coral",
        primaryPink = Color(0xFFFB7185),
        secondaryPurple = Color(0xFFF97316),
        lightPrimary = Color(0xFFE11D48),
        lightSecondary = Color(0xFFEA580C),
        glowColor = Color(0xFFFB923C)
    ),
    OCEAN_CYAN(
        id = "ocean_cyan",
        displayName = "Ocean Cyan",
        primaryPink = Color(0xFF22D3EE),
        secondaryPurple = Color(0xFF6366F1),
        lightPrimary = Color(0xFF0891B2),
        lightSecondary = Color(0xFF4338CA),
        glowColor = Color(0xFF38BDF8)
    ),
    EMERALD_MINT(
        id = "emerald_mint",
        displayName = "Emerald Mint",
        primaryPink = Color(0xFF34D399),
        secondaryPurple = Color(0xFF0EA5E9),
        lightPrimary = Color(0xFF059669),
        lightSecondary = Color(0xFF0284C7),
        glowColor = Color(0xFF2DD4BF)
    ),
    ROYAL_INDIGO(
        id = "royal_indigo",
        displayName = "Royal Indigo",
        primaryPink = Color(0xFF818CF8),
        secondaryPurple = Color(0xFFC084FC),
        lightPrimary = Color(0xFF4F46E5),
        lightSecondary = Color(0xFF9333EA),
        glowColor = Color(0xFFA78BFA)
    );

    companion object {
        fun fromId(id: String): AmeliaAccentTheme {
            val normalized = when (id) {
                "rose_violet" -> "amelia_pink"
                "sunset_plum" -> "sunset_coral"
                "neon_lilac" -> "royal_indigo"
                else -> id
            }
            return entries.firstOrNull { it.id == normalized } ?: AMELIA_PINK
        }
    }
}
