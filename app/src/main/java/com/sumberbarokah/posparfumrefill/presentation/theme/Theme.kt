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
    primary = BrandBlack,
    onPrimary = Color.White,
    primaryContainer = BrandGoldSoftLight,
    onPrimaryContainer = PosTextPrimaryLight,
    secondary = BrandGoldDeep,
    onSecondary = BrandBlack,
    secondaryContainer = BrandGoldSoftLight,
    onSecondaryContainer = PosTextPrimaryLight,
    tertiary = BrandGold,
    onTertiary = BrandBlack,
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
    primary = BrandGold,
    onPrimary = BrandBlack,
    primaryContainer = BrandGoldSoftDark,
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = BrandGoldDeep,
    onSecondary = BrandBlack,
    secondaryContainer = BrandGoldSoftDark,
    onSecondaryContainer = BrandGold,
    tertiary = BrandGold,
    onTertiary = BrandBlack,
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
    if (LocalPosDarkTheme.current) BrandGoldSoftDark else BrandGoldSoftLight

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
