package com.halil.pdfstudiogo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.halil.pdfstudiogo.model.ThemeMode

@Immutable
data class PdfStudioExtendedColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val subtleBorder: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val DarkExtended = PdfStudioExtendedColors(
    isDark = true,
    cardSurface = PdfStudioColors.DarkSurface,
    elevatedSurface = PdfStudioColors.DarkSurfaceElevated,
    subtleBorder = PdfStudioColors.DarkOutline,
    glassSurface = PdfStudioColors.DarkGlassFill,
    glassBorder = PdfStudioColors.DarkGlassBorder,
    textPrimary = PdfStudioColors.DarkTextPrimary,
    textSecondary = PdfStudioColors.DarkTextSecondary
)

private val LightExtended = PdfStudioExtendedColors(
    isDark = false,
    cardSurface = PdfStudioColors.LightSurface,
    elevatedSurface = PdfStudioColors.LightSurfaceElevated,
    subtleBorder = PdfStudioColors.LightOutline,
    glassSurface = PdfStudioColors.LightGlassFill,
    glassBorder = PdfStudioColors.LightGlassBorder,
    textPrimary = PdfStudioColors.LightTextPrimary,
    textSecondary = PdfStudioColors.LightTextSecondary
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = PdfStudioColors.AccentCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1B22),
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = PdfStudioColors.AccentIndigo,
    onSecondary = Color.White,
    tertiary = PdfStudioColors.AccentTeal,
    onTertiary = Color.White,
    background = PdfStudioColors.DarkBackground,
    onBackground = PdfStudioColors.DarkTextPrimary,
    surface = PdfStudioColors.DarkSurface,
    onSurface = PdfStudioColors.DarkTextPrimary,
    surfaceVariant = PdfStudioColors.DarkSurfaceElevated,
    onSurfaceVariant = PdfStudioColors.DarkTextSecondary,
    outline = PdfStudioColors.DarkOutline,
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = PdfStudioColors.AccentCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E7),
    onPrimaryContainer = Color(0xFF6B101D),
    secondary = PdfStudioColors.AccentIndigo,
    onSecondary = Color.White,
    tertiary = PdfStudioColors.AccentTeal,
    onTertiary = Color.White,
    background = PdfStudioColors.LightBackground,
    onBackground = PdfStudioColors.LightTextPrimary,
    surface = PdfStudioColors.LightSurface,
    onSurface = PdfStudioColors.LightTextPrimary,
    surfaceVariant = PdfStudioColors.LightSurfaceElevated,
    onSurfaceVariant = PdfStudioColors.LightTextSecondary,
    outline = PdfStudioColors.LightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun PdfStudioTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) DarkExtended else LightExtended

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PdfStudioTypography,
            content = content
        )
    }
}

object PdfStudioThemeTokens {
    val extended: PdfStudioExtendedColors
        @Composable get() = LocalExtendedColors.current
}
