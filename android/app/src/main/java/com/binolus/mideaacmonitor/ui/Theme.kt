package com.binolus.mideaacmonitor.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object ExpressiveShape {
    val ExtraSmall = 6.dp
    val Small = 12.dp
    val Medium = 16.dp
    val Large = 22.dp
    val ExtraLarge = 28.dp
    val Pill = RoundedCornerShape(50)
}

data class AppColors(
    val bg: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val ink: Color,
    val inkMuted: Color,
    val border: Color,
    val accent: Color,
    val accentInk: Color,
    val accentTint: Color,
    val accentTintInk: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val thermal: Color,
    val warnBg: Color,
    val warnInk: Color,
    val powerOn: Color,
    val powerOnInk: Color,
    val powerOnBg: Color,
    val errBg: Color,
    val errInk: Color,
    val isDark: Boolean
)

private val ExpressiveLightScheme = lightColorScheme(
    primary = Color(0xFF00677D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB5EBFF),
    onPrimaryContainer = Color(0xFF001F27),
    secondary = Color(0xFF4B626B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEE7F1),
    onSecondaryContainer = Color(0xFF061E26),
    tertiary = Color(0xFF9E421A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCE),
    onTertiaryContainer = Color(0xFF380D00),
    background = Color(0xFFF5F8FA),
    onBackground = Color(0xFF161D20),
    surface = Color(0xFFF5F8FA),
    onSurface = Color(0xFF161D20),
    surfaceVariant = Color(0xFFDBE4E8),
    onSurfaceVariant = Color(0xFF3F484C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF4F6),
    surfaceContainer = Color(0xFFE8EEF1),
    surfaceContainerHigh = Color(0xFFE2E9EC),
    surfaceContainerHighest = Color(0xFFDCE3E7),
    outline = Color(0xFF6F797D),
    outlineVariant = Color(0xFFBFC8CC),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val ExpressiveDarkScheme = darkColorScheme(
    primary = Color(0xFF7FD2F2),
    onPrimary = Color(0xFF003543),
    primaryContainer = Color(0xFF004E60),
    onPrimaryContainer = Color(0xFFB5EBFF),
    secondary = Color(0xFFB2CBD5),
    onSecondary = Color(0xFF1D343C),
    secondaryContainer = Color(0xFF344A53),
    onSecondaryContainer = Color(0xFFCEE7F1),
    tertiary = Color(0xFFFFB599),
    onTertiary = Color(0xFF5B1B00),
    tertiaryContainer = Color(0xFF7D2D09),
    onTertiaryContainer = Color(0xFFFFDBCE),
    background = Color(0xFF0E1417),
    onBackground = Color(0xFFDEE3E6),
    surface = Color(0xFF0E1417),
    onSurface = Color(0xFFDEE3E6),
    surfaceVariant = Color(0xFF3F484C),
    onSurfaceVariant = Color(0xFFBFC8CC),
    surfaceContainerLowest = Color(0xFF090F12),
    surfaceContainerLow = Color(0xFF161D20),
    surfaceContainer = Color(0xFF1A2124),
    surfaceContainerHigh = Color(0xFF242B2F),
    surfaceContainerHighest = Color(0xFF2F363A),
    outline = Color(0xFF899296),
    outlineVariant = Color(0xFF3F484C),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private fun buildAppColors(scheme: ColorScheme, isDark: Boolean): AppColors {
    return AppColors(
        bg = scheme.background,
        surfaceLowest = scheme.surfaceContainerLowest,
        surfaceLow = scheme.surfaceContainerLow,
        surface = scheme.surfaceContainer,
        surfaceHigh = scheme.surfaceContainerHigh,
        surfaceHighest = scheme.surfaceContainerHighest,
        ink = scheme.onSurface,
        inkMuted = scheme.onSurfaceVariant,
        border = scheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.6f),
        accent = scheme.primary,
        accentInk = scheme.onPrimary,
        accentTint = scheme.primaryContainer,
        accentTintInk = scheme.onPrimaryContainer,
        secondaryContainer = scheme.secondaryContainer,
        onSecondaryContainer = scheme.onSecondaryContainer,
        thermal = if (isDark) Color(0xFFFB923C) else Color(0xFFB53D0B),
        warnBg = if (isDark) Color(0xFF3E2716) else Color(0xFFFCE8D5),
        warnInk = if (isDark) Color(0xFFFDBA74) else Color(0xFF7C2D12),
        powerOn = if (isDark) Color(0xFF34D399) else Color(0xFF0E6B47),
        powerOnInk = if (isDark) Color(0xFF05291B) else Color(0xFFFFFFFF),
        powerOnBg = if (isDark) Color(0xFF0D3A2A) else Color(0xFFD1F4E5),
        errBg = scheme.errorContainer,
        errInk = scheme.onErrorContainer,
        isDark = isDark
    )
}

val LocalAppColors = staticCompositionLocalOf { buildAppColors(ExpressiveLightScheme, false) }

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(ExpressiveShape.ExtraSmall),
    small = RoundedCornerShape(ExpressiveShape.Small),
    medium = RoundedCornerShape(ExpressiveShape.Medium),
    large = RoundedCornerShape(ExpressiveShape.Large),
    extraLarge = RoundedCornerShape(ExpressiveShape.ExtraLarge)
)

@Composable
fun MideaMonitorTheme(
    themeMode: String,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val ctx = LocalContext.current
    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        if (isDark) ExpressiveDarkScheme else ExpressiveLightScheme
    }
    val appColors = buildAppColors(scheme, isDark)

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = ExpressiveShapes,
            content = content
        )
    }
}
