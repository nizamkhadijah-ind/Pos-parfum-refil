package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class PosThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

val LocalPosDarkTheme = staticCompositionLocalOf { false }

val LightPosColorScheme = lightColorScheme(
    primary = BrandPlum,
    onPrimary = Color.White,
    primaryContainer = PosSelectedNavLight,
    onPrimaryContainer = BrandPlum,
    secondary = BrandOrchid,
    onSecondary = PosBackgroundDark,
    secondaryContainer = BrandOrchidSoft,
    onSecondaryContainer = BrandPlum,
    tertiary = BrandPlumDeep,
    onTertiary = Color.White,
    background = PosBackgroundLight,
    onBackground = PosTextPrimaryLight,
    surface = PosSurfaceLight,
    onSurface = PosTextPrimaryLight,
    surfaceVariant = PosSurfaceVariantLight,
    onSurfaceVariant = PosTextSecondaryLight,
    surfaceContainerLowest = PosSurfaceLight,
    surfaceContainerLow = PosSurfaceLight,
    surfaceContainer = PosShellChromeLight,
    surfaceContainerHigh = PosSurfaceVariantLight,
    surfaceContainerHighest = PosBorderLight,
    outline = PosBorderLight,
    outlineVariant = PosBorderLight,
    error = PosError,
    onError = Color.White
)

val DarkPosColorScheme = darkColorScheme(
    primary = BrandOrchid,
    onPrimary = PosBackgroundDark,
    primaryContainer = PosSelectedNavDark,
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = BrandPlum,
    onSecondary = PosTextPrimaryDark,
    secondaryContainer = PosSelectedNavDark,
    onSecondaryContainer = PosTextPrimaryDark,
    tertiary = BrandPlumDeep,
    onTertiary = PosTextPrimaryDark,
    background = PosBackgroundDark,
    onBackground = PosTextPrimaryDark,
    surface = PosSurfaceDark,
    onSurface = PosTextPrimaryDark,
    surfaceVariant = PosSurfaceVariantDark,
    onSurfaceVariant = PosTextSecondaryDark,
    surfaceContainerLowest = PosBackgroundDark,
    surfaceContainerLow = PosSurfaceDark,
    surfaceContainer = PosShellChromeDark,
    surfaceContainerHigh = PosSurfaceVariantDark,
    surfaceContainerHighest = PosBorderDark,
    outline = PosBorderDark,
    outlineVariant = PosBorderDark,
    error = PosError,
    onError = Color.White
)

@Composable
fun posShellChromeColor(): Color =
    if (LocalPosDarkTheme.current) PosShellChromeDark else PosShellChromeLight

@Composable
fun posActiveMenuColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosSelectedNavLight

@Composable
fun posBrandAccentColor(): Color =
    if (LocalPosDarkTheme.current) BrandOrchid else BrandPlum

@Composable
fun isPosDarkThemeActive(themeMode: PosThemeMode): Boolean = when (themeMode) {
    PosThemeMode.LIGHT -> false
    PosThemeMode.DARK -> true
    PosThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun PosParfumTheme(
    themeMode: PosThemeMode = PosThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = isPosDarkThemeActive(themeMode)

    CompositionLocalProvider(LocalPosDarkTheme provides useDarkTheme) {
        MaterialTheme(
            colorScheme = if (useDarkTheme) DarkPosColorScheme else LightPosColorScheme,
            typography = PosTypography,
            shapes = PosShapes,
            content = content
        )
    }
}
