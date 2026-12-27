package com.sandeshkosh.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.sandeshkosh.app.domain.model.AppThemeMode

data class MattePalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val navBg: Color,
    val navBorder: Color,
    val navActivePillBg: Color,
    val navActiveBorder: Color,
    val navActiveIcon: Color,
    val navActiveText: Color,
)

val MatteDarkPalette = MattePalette(
    isDark = true,
    canvas = Color(0xFF121316),
    surface = Color(0xFF1B1D22),
    surfaceElevated = Color(0xFF1F2229),
    border = Color(0xFF2C303A),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceMuted = Color(0xFF9CA3AF),
    primary = Color(0xFFFB923C),
    onPrimary = Color(0xFF121316),
    accentContainer = Color(0xFF2E2018),
    onAccentContainer = Color(0xFFFDBA74),
    danger = Color(0xFFF87171),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    navBg = Color(0xE01D2026),
    navBorder = Color.White.copy(alpha = 0.12f),
    navActivePillBg = Color.White.copy(alpha = 0.12f),
    navActiveBorder = Color.Transparent,
    navActiveIcon = Color(0xFFFB923C),
    navActiveText = Color(0xFFFFFFFF),
)

val MatteLightPalette = MattePalette(
    isDark = false,
    canvas = Color(0xFFF6F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0xFFDFE3EA),
    onSurface = Color(0xFF111318),
    onSurfaceMuted = Color(0xFF525866),
    primary = Color(0xFFEA580C),
    onPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFFFF1E6),
    onAccentContainer = Color(0xFF9A3412),
    danger = Color(0xFFDC2626),
    success = Color(0xFF15803D),
    warning = Color(0xFFB45309),
    navBg = Color(0xEBFFFFFF),
    navBorder = Color(0xFFDFE3EA),
    navActivePillBg = Color(0xFFFFF1E6),
    navActiveBorder = Color(0x99FDBA74),
    navActiveIcon = Color(0xFFEA580C),
    navActiveText = Color(0xFFEA580C),
)

val AmoledMattePalette = MattePalette(
    isDark = true,
    canvas = Color(0xFF000000),
    surface = Color(0xFF121316),
    surfaceElevated = Color(0xFF181A1F),
    border = Color(0xFF262932),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceMuted = Color(0xFF9CA3AF),
    primary = Color(0xFFFB923C),
    onPrimary = Color(0xFF000000),
    accentContainer = Color(0xFF2B1C14),
    onAccentContainer = Color(0xFFFDBA74),
    danger = Color(0xFFF87171),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    navBg = Color(0xE6111317),
    navBorder = Color.White.copy(alpha = 0.12f),
    navActivePillBg = Color.White.copy(alpha = 0.12f),
    navActiveBorder = Color.Transparent,
    navActiveIcon = Color(0xFFFB923C),
    navActiveText = Color(0xFFFFFFFF),
)

fun isEffectiveDarkTheme(themeMode: AppThemeMode, isSystemInDark: Boolean): Boolean = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDark
    AppThemeMode.MATTE_DARK, AppThemeMode.AMOLED -> true
    AppThemeMode.MATTE_LIGHT -> false
}

fun resolveMattePalette(themeMode: AppThemeMode, isSystemInDark: Boolean): MattePalette = when (themeMode) {
    AppThemeMode.SYSTEM -> if (isSystemInDark) MatteDarkPalette else MatteLightPalette
    AppThemeMode.MATTE_DARK -> MatteDarkPalette
    AppThemeMode.MATTE_LIGHT -> MatteLightPalette
    AppThemeMode.AMOLED -> AmoledMattePalette
}
