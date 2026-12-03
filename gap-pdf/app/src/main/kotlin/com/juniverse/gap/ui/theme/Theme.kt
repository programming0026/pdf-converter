package com.juniverse.gap.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Color palette of the app (indigo/cyan, inherited from react-pdf).
 *
 * @author Java Universe
 */
object Palette {
    val Brand50 = Color(0xFFEEF2FF)
    val Brand100 = Color(0xFFE0E7FF)
    val Brand200 = Color(0xFFC7D2FE)
    val Brand300 = Color(0xFFA5B4FC)
    val Brand400 = Color(0xFF818CF8)
    val Brand500 = Color(0xFF6366F1)
    val Brand600 = Color(0xFF4F46E5)
    val Brand700 = Color(0xFF4338CA)
    val Brand900 = Color(0xFF312E81)

    val Accent400 = Color(0xFF22D3EE)
    val Accent500 = Color(0xFF06B6D4)
    val Accent600 = Color(0xFF0891B2)

    val Violet500 = Color(0xFF8B5CF6)
    val Violet600 = Color(0xFF7C3AED)
    val Rose500 = Color(0xFFF43F5E)
    val Rose600 = Color(0xFFE11D48)
    val Emerald500 = Color(0xFF10B981)
    val Emerald600 = Color(0xFF059669)

    val Slate50 = Color(0xFFF8FAFC)
    val Slate100 = Color(0xFFF1F5F9)
    val Slate200 = Color(0xFFE2E8F0)
    val Slate300 = Color(0xFFCBD5E1)
    val Slate400 = Color(0xFF94A3B8)
    val Slate500 = Color(0xFF64748B)
    val Slate700 = Color(0xFF334155)
    val Slate800 = Color(0xFF1E293B)
    val Slate900 = Color(0xFF0F172A)
    val Slate950 = Color(0xFF020617)
}

private val LightColors = lightColorScheme(
    primary = Palette.Brand600,
    onPrimary = Color.White,
    primaryContainer = Palette.Brand50,
    onPrimaryContainer = Palette.Brand700,
    secondary = Palette.Accent500,
    onSecondary = Color.White,
    background = Palette.Slate50,
    onBackground = Palette.Slate900,
    surface = Color.White,
    onSurface = Palette.Slate900,
    surfaceVariant = Palette.Slate100,
    onSurfaceVariant = Palette.Slate500,
    outline = Palette.Slate200,
    outlineVariant = Palette.Slate200,
    error = Palette.Rose600,
)

private val DarkColors = darkColorScheme(
    primary = Palette.Brand400,
    onPrimary = Palette.Slate950,
    primaryContainer = Palette.Brand900,
    onPrimaryContainer = Palette.Brand200,
    secondary = Palette.Accent400,
    onSecondary = Palette.Slate950,
    background = Palette.Slate950,
    onBackground = Color.White,
    surface = Palette.Slate900,
    onSurface = Palette.Slate100,
    surfaceVariant = Palette.Slate800,
    onSurfaceVariant = Palette.Slate400,
    outline = Palette.Slate800,
    outlineVariant = Palette.Slate800,
    error = Palette.Rose500,
)

/** Bold titles (the web uses Lexend; here the system sans-serif so it does not depend on the network). */
private val Display = FontFamily.SansSerif

private val AppTypography = Typography(
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

/** User preference: null = follow the system. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * Applies the app theme.
 *
 * @param darkOverride true or false to force a theme, null to follow the system
 * @param content the content that uses the theme
 */
@Composable
fun GapTheme(darkOverride: Boolean? = null, content: @Composable () -> Unit) {
    val dark = darkOverride ?: isSystemInDarkTheme()
    androidx.compose.runtime.CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
