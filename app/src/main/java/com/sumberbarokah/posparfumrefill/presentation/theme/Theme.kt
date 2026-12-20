package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

enum class PosThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

val LocalPosDarkTheme = staticCompositionLocalOf { false }

val LightPosColorScheme = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = PosSelectedNavLight,
    onPrimaryContainer = BrandEmeraldDeep,
    secondary = BrandSage,
    onSecondary = BrandEmeraldDeep,
    secondaryContainer = PosSelectedNavLight,
    onSecondaryContainer = BrandEmeraldDeep,
    tertiary = BrandEmeraldDeep,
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
    // Sage provides AAA/AA readability for interactive text, icons, and focus borders on dark surfaces.
    // Primary filled buttons explicitly use BrandEmerald (#176B58) with white text (6.40:1) via posPrimaryButtonColors().
    primary = BrandSage,
    onPrimary = PosBackgroundDark,
    primaryContainer = PosSelectedNavDark,
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = BrandEmerald,
    onSecondary = Color.White,
    secondaryContainer = PosSelectedNavDark,
    onSecondaryContainer = PosTextPrimaryDark,
    tertiary = BrandEmeraldDeep,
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
    if (LocalPosDarkTheme.current) BrandSage else BrandEmerald

@Composable
fun posBrandIdentityColor(): Color = BrandEmeraldDeep

@Composable
fun posSelectedNavContentColor(): Color =
    if (LocalPosDarkTheme.current) PosTextPrimaryDark else BrandEmeraldDeep

@Composable
fun posPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = BrandEmerald,
    contentColor = Color.White,
    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
)

@Composable
fun posFilterChipColors(): SelectableChipColors {
    val isDark = LocalPosDarkTheme.current
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = posActiveMenuColor(),
        selectedLabelColor = if (isDark) PosTextPrimaryDark else BrandEmeraldDeep,
        selectedLeadingIconColor = if (isDark) BrandSage else BrandEmeraldDeep,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    )
}

@Composable
fun posFilterChipBorder(
    selected: Boolean,
    enabled: Boolean = true
): BorderStroke = FilterChipDefaults.filterChipBorder(
    enabled = enabled,
    selected = selected,
    selectedBorderColor = posBrandAccentColor(),
    selectedBorderWidth = 1.5.dp,
    borderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
)

@Composable
fun posOutlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    errorContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = posBrandAccentColor(),
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = posBrandAccentColor(),
    cursorColor = posBrandAccentColor()
)

@Composable
fun posInfoSoftContainerColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosSelectedNavLight

@Composable
fun posInfoBorderColor(): Color =
    if (LocalPosDarkTheme.current) BrandSage.copy(alpha = 0.45f) else BrandSage

@Composable
fun posSuccessInkColor(): Color =
    if (LocalPosDarkTheme.current) lerp(PosSuccess, Color.White, 0.30f) else PosSuccess

@Composable
fun posWarningInkColor(): Color =
    if (LocalPosDarkTheme.current) {
        lerp(PosWarning, Color.White, 0.25f)
    } else {
        lerp(PosWarning, Color.Black, 0.20f)
    }

@Composable
fun posErrorInkColor(): Color =
    if (LocalPosDarkTheme.current) lerp(PosError, Color.White, 0.35f) else PosError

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
