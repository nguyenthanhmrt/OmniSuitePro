package com.omnisuite.pro.ui.theme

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
import com.omnisuite.pro.model.AppThemeMode

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val bgBase: Color,
    val bgAuroraTop: Color,
    val bgAuroraMid: Color,
    val bgAuroraBottom: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentIndigo: Color,
    val accentViolet: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentRose: Color,
    val navBarBg: Color
)

val DarkLiquidGlassPalette = LiquidGlassPalette(
    isDark = true,
    bgBase = Color(0xFF04060B),
    bgAuroraTop = Color(0x3638BDF8),
    bgAuroraMid = Color(0x286366F1),
    bgAuroraBottom = Color(0x24A855F7),
    glassSurface = Color(0x19FFFFFF),
    glassSurfaceStrong = Color(0x2917223B),
    glassBorderTop = Color(0x45FFFFFF),
    glassBorderBottom = Color(0x12FFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF64748B),
    accentCyan = Color(0xFF38BDF8),
    accentIndigo = Color(0xFF6366F1),
    accentViolet = Color(0xFFA855F7),
    accentEmerald = Color(0xFF10B981),
    accentAmber = Color(0xFFF59E0B),
    accentRose = Color(0xFFF43F5E),
    navBarBg = Color(0xCC0A101F)
)

val LightLiquidGlassPalette = LiquidGlassPalette(
    isDark = false,
    bgBase = Color(0xFFF1F5FB),
    bgAuroraTop = Color(0x4438BDF8),
    bgAuroraMid = Color(0x33818CF8),
    bgAuroraBottom = Color(0x2CC084FC),
    glassSurface = Color(0xB8FFFFFF),
    glassSurfaceStrong = Color(0xE0FFFFFF),
    glassBorderTop = Color(0xF0FFFFFF),
    glassBorderBottom = Color(0x44CBD5E1),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    accentCyan = Color(0xFF0284C7),
    accentIndigo = Color(0xFF4F46E5),
    accentViolet = Color(0xFF9333EA),
    accentEmerald = Color(0xFF059669),
    accentAmber = Color(0xFFD97706),
    accentRose = Color(0xFFE11D48),
    navBarBg = Color(0xE6FFFFFF)
)

val LocalLiquidGlass = staticCompositionLocalOf { DarkLiquidGlassPalette }

private val OmniTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
)

@Composable
fun OmniSuiteTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.AMOLED_DARK -> true
        AppThemeMode.LIGHT_FROST -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkLiquidGlassPalette else LightLiquidGlassPalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accentCyan,
            secondary = palette.accentIndigo,
            tertiary = palette.accentViolet,
            background = palette.bgBase,
            surface = Color(0xFF0B1120),
            onPrimary = Color(0xFF04060B),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accentCyan,
            secondary = palette.accentIndigo,
            tertiary = palette.accentViolet,
            background = palette.bgBase,
            surface = Color(0xFFFFFFFF),
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalLiquidGlass provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OmniTypography,
            content = content
        )
    }
}
