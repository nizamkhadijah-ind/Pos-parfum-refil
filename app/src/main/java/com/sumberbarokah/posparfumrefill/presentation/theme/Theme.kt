package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class PosThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

private val LightColorScheme = lightColorScheme(
    primary = PosPrimary,
    onPrimary = Color.White,
    primaryContainer = PosPrimary.copy(alpha = 0.12f),
    onPrimaryContainer = PosPrimaryDark,
    secondary = PosAccent,
    onSecondary = PosTextPrimaryLight,
    background = PosBackgroundLight,
    onBackground = PosTextPrimaryLight,
    surface = PosSurfaceLight,
    onSurface = PosTextPrimaryLight,
    surfaceVariant = PosBackgroundLight,
    onSurfaceVariant = PosTextSecondaryLight,
    outline = PosBorderLight,
    error = PosError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = PosPrimary,
    onPrimary = Color.White,
    primaryContainer = PosPrimaryDark.copy(alpha = 0.35f),
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = PosAccent,
    onSecondary = PosBackgroundDark,
    background = PosBackgroundDark,
    onBackground = PosTextPrimaryDark,
    surface = PosSurfaceDark,
    onSurface = PosTextPrimaryDark,
    surfaceVariant = PosBackgroundDark,
    onSurfaceVariant = PosTextSecondaryDark,
    outline = PosBorderDark,
    error = PosError,
    onError = Color.White
)

@Composable
fun PosParfumTheme(
    themeMode: PosThemeMode = PosThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        PosThemeMode.LIGHT -> false
        PosThemeMode.DARK -> true
        PosThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme,
        typography = PosTypography,
        shapes = PosShapes,
        content = content
    )
}
