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
    primary = PosPrimaryAction,
    onPrimary = PosPrimaryActionText,
    primaryContainer = PosSelectedNavLight,
    onPrimaryContainer = PosSelectionText,
    secondary = PosSelectionAccent,
    onSecondary = PosSelectionText,
    secondaryContainer = PosSelectedNavLight,
    onSecondaryContainer = PosSelectionText,
    tertiary = PosHeaderJadeLight,
    onTertiary = PosHeaderMenuContent,
    background = PosBackgroundLight,
    onBackground = PosTextPrimaryLight,
    surface = PosSurfaceLight,
    onSurface = PosTextPrimaryLight,
    surfaceVariant = PosSelectedNavLight,
    onSurfaceVariant = PosTextSecondaryLight,
    surfaceContainerLowest = PosElevatedSurfaceLight,
    surfaceContainerLow = PosBackgroundLight,
    surfaceContainer = PosHeaderJadeLight,
    surfaceContainerHigh = PosElevatedSurfaceLight,
    surfaceContainerHighest = PosBorderLight,
    outline = PosBorderLight,
    outlineVariant = PosBorderLight,
    error = PosError,
    onError = Color.White
)

val DarkPosColorScheme = darkColorScheme(
    // Selection accent (#A8E6CF) ensures high readability for interactive text, icons, and focus borders on dark surfaces.
    // Primary filled buttons explicitly use PosPrimaryAction (#047857) with white text (5.48:1) via posPrimaryButtonColors().
    primary = PosSelectionAccent,
    onPrimary = PosSelectionText,
    primaryContainer = PosSelectedNavDark,
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = PosPrimaryAction,
    onSecondary = PosPrimaryActionText,
    secondaryContainer = PosSelectedNavDark,
    onSecondaryContainer = PosTextPrimaryDark,
    tertiary = PosHeaderJadeDark,
    onTertiary = PosHeaderMenuContent,
    background = PosBackgroundDark,
    onBackground = PosTextPrimaryDark,
    surface = PosSurfaceDark,
    onSurface = PosTextPrimaryDark,
    surfaceVariant = PosElevatedSurfaceDark,
    onSurfaceVariant = PosTextSecondaryDark,
    surfaceContainerLowest = PosBackgroundDark,
    surfaceContainerLow = PosSurfaceDark,
    surfaceContainer = PosHeaderJadeDark,
    surfaceContainerHigh = PosElevatedSurfaceDark,
    surfaceContainerHighest = PosBorderDark,
    outline = PosBorderDark,
    outlineVariant = PosBorderDark,
    error = PosError,
    onError = Color.White
)

@Composable
fun posShellChromeColor(): Color =
    if (LocalPosDarkTheme.current) PosHeaderJadeDark else PosHeaderJadeLight

@Composable
fun posShellContentColor(): Color = PosHeaderMenuContent

@Composable
fun posShellDisabledContentColor(): Color = PosHeaderMenuDisabled

@Composable
fun posShellSelectedIndicatorColor(): Color = PosSelectionText

@Composable
fun posElevatedSurfaceColor(): Color =
    if (LocalPosDarkTheme.current) PosElevatedSurfaceDark else PosElevatedSurfaceLight

@Composable
fun posActiveMenuColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosSelectedNavLight

@Composable
fun posBrandAccentColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectionAccent else PosPrimaryAction

@Composable
fun posBrandIdentityColor(): Color = PosSelectionText

@Composable
fun posSelectedNavContentColor(): Color =
    if (LocalPosDarkTheme.current) PosTextPrimaryDark else PosSelectionText

@Composable
fun posPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = PosPrimaryAction,
    contentColor = PosPrimaryActionText,
    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
)

@Composable
fun posFilterChipColors(): SelectableChipColors {
    val isDark = LocalPosDarkTheme.current
    return FilterChipDefaults.filterChipColors(
        containerColor = if (isDark) PosSurfaceDark else PosElevatedSurfaceLight,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = if (isDark) PosSelectedNavDark else PosSelectedNavLight,
        selectedLabelColor = if (isDark) PosTextPrimaryDark else PosSelectionText,
        selectedLeadingIconColor = if (isDark) PosSelectionAccent else PosSelectionText,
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
    selectedBorderColor = if (LocalPosDarkTheme.current) PosSelectionAccent else PosPrimaryAction,
    selectedBorderWidth = 1.5.dp,
    borderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
)

@Composable
fun posOutlinedTextFieldColors(): TextFieldColors {
    val isDark = LocalPosDarkTheme.current
    val inputBg = if (isDark) PosSurfaceDark else PosElevatedSurfaceLight
    val accent = posBrandAccentColor()
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = inputBg,
        unfocusedContainerColor = inputBg,
        errorContainerColor = inputBg,
        focusedBorderColor = accent,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = accent,
        cursorColor = accent
    )
}

@Composable
fun posInfoSoftContainerColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosSelectedNavLight

@Composable
fun posInfoBorderColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectionAccent.copy(alpha = 0.55f) else PosBorderLight

@Composable
fun posSuccessInkColor(): Color =
    if (LocalPosDarkTheme.current) lerp(PosSuccess, Color.White, 0.38f) else PosSuccess

@Composable
fun posWarningInkColor(): Color =
    if (LocalPosDarkTheme.current) {
        lerp(PosWarning, Color.White, 0.32f)
    } else {
        lerp(PosWarning, Color.Black, 0.22f)
    }

@Composable
fun posErrorInkColor(): Color =
    if (LocalPosDarkTheme.current) lerp(PosError, Color.White, 0.38f) else PosError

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
