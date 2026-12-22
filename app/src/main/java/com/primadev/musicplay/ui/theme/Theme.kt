package com.primadev.musicplay.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val canvas: Color,
    val auraA: Color,
    val auraB: Color,
    val glassFill: Color,
    val glassStrong: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val divider: Color
)

val LocalGlassPalette = staticCompositionLocalOf {
    GlassPalette(
        isDark = false,
        canvas = LightCanvas,
        auraA = LightAuraPrimary,
        auraB = LightAuraSecondary,
        glassFill = LightGlassFill,
        glassStrong = LightGlassStrong,
        rimTop = LightGlassRimTop,
        rimBottom = LightGlassRimBottom,
        textPrimary = LightOnSurface,
        textMuted = LightOnSurfaceMuted,
        accent = AccentCoral,
        accentSoft = AccentCoralSoft,
        divider = Color(0x14000000)
    )
}

private val LightColors = lightColorScheme(
    primary = AccentCoral,
    onPrimary = AccentOnPrimary,
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightGlassStrong,
    onSurface = LightOnSurface,
    surfaceVariant = Color(0xFFE7EAF2),
    onSurfaceVariant = LightOnSurfaceMuted
)

private val DarkColors = darkColorScheme(
    primary = AccentCoralDark,
    onPrimary = AccentOnPrimary,
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = Color(0xFF171A24),
    onSurface = DarkOnSurface,
    surfaceVariant = Color(0xFF232735),
    onSurfaceVariant = DarkOnSurfaceMuted
)

private val MusicPlayTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun MusicPlayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val glass = if (darkTheme) {
        GlassPalette(
            isDark = true,
            canvas = DarkCanvas,
            auraA = DarkAuraPrimary,
            auraB = DarkAuraSecondary,
            glassFill = DarkGlassFill,
            glassStrong = DarkGlassStrong,
            rimTop = DarkGlassRimTop,
            rimBottom = DarkGlassRimBottom,
            textPrimary = DarkOnSurface,
            textMuted = DarkOnSurfaceMuted,
            accent = AccentCoralDark,
            accentSoft = AccentCoralDark.copy(alpha = 0.2f),
            divider = Color(0x1FFFFFFF)
        )
    } else {
        GlassPalette(
            isDark = false,
            canvas = LightCanvas,
            auraA = LightAuraPrimary,
            auraB = LightAuraSecondary,
            glassFill = LightGlassFill,
            glassStrong = LightGlassStrong,
            rimTop = LightGlassRimTop,
            rimBottom = LightGlassRimBottom,
            textPrimary = LightOnSurface,
            textMuted = LightOnSurfaceMuted,
            accent = AccentCoral,
            accentSoft = AccentCoralSoft,
            divider = Color(0x14000000)
        )
    }

    CompositionLocalProvider(LocalGlassPalette provides glass) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = MusicPlayTypography,
            content = content
        )
    }
}
