package com.binolus.mideaacmonitor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val inkMuted: Color,
    val border: Color,
    val accent: Color,
    val accentInk: Color,
    val accentTint: Color,
    val accentTintInk: Color,
    val thermal: Color,
    val warnBg: Color,
    val warnInk: Color,
    val powerOn: Color,
    val powerOnInk: Color,
    val errBg: Color,
    val errInk: Color
)

val LightAppColors = AppColors(
    bg = Color(0xFFF3F1EC),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEAE6DE),
    ink = Color(0xFF14191F),
    inkMuted = Color(0xFF47525E),
    border = Color(0xFFD2CEC4),
    accent = Color(0xFF0B6678),
    accentInk = Color(0xFFFFFFFF),
    accentTint = Color(0xFFE1F2F5),
    accentTintInk = Color(0xFF084F5E),
    thermal = Color(0xFFB53D0B),
    warnBg = Color(0xFFFCEEE7),
    warnInk = Color(0xFF8C2D05),
    powerOn = Color(0xFF0E6B47),
    powerOnInk = Color(0xFFFFFFFF),
    errBg = Color(0xFFFEF3F2),
    errInk = Color(0xFFB42318)
)

val DarkAppColors = AppColors(
    bg = Color(0xFF11161C),
    surface = Color(0xFF181F27),
    surfaceAlt = Color(0xFF222B35),
    ink = Color(0xFFEDF2F7),
    inkMuted = Color(0xFFA5B2C0),
    border = Color(0xFF2C3744),
    accent = Color(0xFF38BDF8),
    accentInk = Color(0xFF0B1218),
    accentTint = Color(0xFF122D3D),
    accentTintInk = Color(0xFF7DD3FC),
    thermal = Color(0xFFFB923C),
    warnBg = Color(0xFF332014),
    warnInk = Color(0xFFFDBA74),
    powerOn = Color(0xFF34D399),
    powerOnInk = Color(0xFF092219),
    errBg = Color(0xFF3B1619),
    errInk = Color(0xFFFCA5A5)
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

@Composable
fun MideaMonitorTheme(themeMode: String, content: @Composable () -> Unit) {
    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val appColors = if (isDark) DarkAppColors else LightAppColors
    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = appColors.accent,
            onPrimary = appColors.accentInk,
            background = appColors.bg,
            onBackground = appColors.ink,
            surface = appColors.surface,
            onSurface = appColors.ink,
            surfaceVariant = appColors.surfaceAlt,
            onSurfaceVariant = appColors.inkMuted,
            outline = appColors.border,
            error = appColors.errInk
        )
    } else {
        lightColorScheme(
            primary = appColors.accent,
            onPrimary = appColors.accentInk,
            background = appColors.bg,
            onBackground = appColors.ink,
            surface = appColors.surface,
            onSurface = appColors.ink,
            surfaceVariant = appColors.surfaceAlt,
            onSurfaceVariant = appColors.inkMuted,
            outline = appColors.border,
            error = appColors.errInk
        )
    }

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(colorScheme = m3Scheme, content = content)
    }
}
