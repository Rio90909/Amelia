package com.amelia.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class AmeliaExtendedColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPink: Color,
    val accentPurple: Color,
    val accentGlow: Color,
    val onlineGreen: Color
) {
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(bgTop, bgBottom))

    val primaryGradient: Brush
        get() = Brush.horizontalGradient(listOf(accentPink, accentPurple))

    val orbGradient: Brush
        get() = Brush.linearGradient(listOf(accentPink, accentPurple))
}

val LocalAmeliaColors = staticCompositionLocalOf {
    AmeliaExtendedColors(
        isDark = true,
        bgTop = AmeliaDarkBgTop,
        bgBottom = AmeliaDarkBgBottom,
        surfaceCard = AmeliaDarkSurface,
        surfaceElevated = AmeliaDarkSurfaceElevated,
        cardBorder = AmeliaDarkBorder,
        textPrimary = AmeliaDarkTextPrimary,
        textSecondary = AmeliaDarkTextSecondary,
        accentPink = AmeliaPink,
        accentPurple = AmeliaPurple,
        accentGlow = AmeliaVioletGlow,
        onlineGreen = AmeliaOnlineGreen
    )
}

@Composable
fun AmeliaTheme(
    darkTheme: Boolean = true,
    accentTheme: AmeliaAccentTheme = AmeliaAccentTheme.AMELIA_PINK,
    content: @Composable () -> Unit
) {
    val extended = if (darkTheme) {
        AmeliaExtendedColors(
            isDark = true,
            bgTop = AmeliaDarkBgTop,
            bgBottom = AmeliaDarkBgBottom,
            surfaceCard = AmeliaDarkSurface,
            surfaceElevated = AmeliaDarkSurfaceElevated,
            cardBorder = AmeliaDarkBorder,
            textPrimary = AmeliaDarkTextPrimary,
            textSecondary = AmeliaDarkTextSecondary,
            accentPink = accentTheme.primaryPink,
            accentPurple = accentTheme.secondaryPurple,
            accentGlow = accentTheme.glowColor,
            onlineGreen = AmeliaOnlineGreen
        )
    } else {
        AmeliaExtendedColors(
            isDark = false,
            bgTop = AmeliaLightBgTop,
            bgBottom = AmeliaLightBgBottom,
            surfaceCard = AmeliaLightSurface,
            surfaceElevated = AmeliaLightSurfaceElevated,
            cardBorder = AmeliaLightBorder,
            textPrimary = AmeliaLightTextPrimary,
            textSecondary = AmeliaLightTextSecondary,
            accentPink = accentTheme.lightPrimary,
            accentPurple = accentTheme.lightSecondary,
            accentGlow = accentTheme.primaryPink,
            onlineGreen = Color(0xFF059669)
        )
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentTheme.primaryPink,
            onPrimary = Color.White,
            primaryContainer = Color(0xFF3A1D4D),
            onPrimaryContainer = Color(0xFFFDE7F3),
            secondary = accentTheme.secondaryPurple,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFF281E42),
            onSecondaryContainer = Color(0xFFE9D5FF),
            background = AmeliaDarkBgTop,
            onBackground = AmeliaDarkTextPrimary,
            surface = AmeliaDarkSurface,
            onSurface = AmeliaDarkTextPrimary,
            surfaceVariant = AmeliaDarkSurfaceElevated,
            onSurfaceVariant = AmeliaDarkTextSecondary,
            outline = AmeliaDarkBorder
        )
    } else {
        lightColorScheme(
            primary = accentTheme.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFCE7F3),
            onPrimaryContainer = Color(0xFF3D0827),
            secondary = accentTheme.lightSecondary,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEDE9FE),
            onSecondaryContainer = Color(0xFF2E1065),
            background = AmeliaLightBgTop,
            onBackground = AmeliaLightTextPrimary,
            surface = AmeliaLightSurface,
            onSurface = AmeliaLightTextPrimary,
            surfaceVariant = AmeliaLightSurfaceElevated,
            onSurfaceVariant = AmeliaLightTextSecondary,
            outline = AmeliaLightBorder
        )
    }

    CompositionLocalProvider(LocalAmeliaColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AmeliaTypography,
            content = content
        )
    }
}
