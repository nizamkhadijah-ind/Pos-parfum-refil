package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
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
    primary = PosPrimary,
    onPrimary = PosTextOnPrimary,
    primaryContainer = PosPrimaryLight,
    onPrimaryContainer = PosTextPrimary,
    secondary = PosAccentLight,
    onSecondary = PosTextPrimary,
    secondaryContainer = PosPrimarySoft,
    onSecondaryContainer = PosTextPrimary,
    tertiary = PosPrimaryDark,
    onTertiary = PosTextOnPrimary,
    background = PosAppBackground,
    onBackground = PosTextPrimary,
    surface = PosSurface,
    onSurface = PosTextPrimary,
    surfaceVariant = PosSurfaceSoft,
    onSurfaceVariant = PosTextSecondary,
    surfaceContainerLowest = PosSurface,
    surfaceContainerLow = PosAppBackground,
    surfaceContainer = PosPrimaryDeep,
    surfaceContainerHigh = PosSurface,
    surfaceContainerHighest = PosBorderSubtle,
    outline = PosBorderSubtle,
    outlineVariant = PosChartGridLine,
    error = PosError,
    onError = Color.White
)

val DarkPosColorScheme = darkColorScheme(
    primary = PosAccentLight,
    onPrimary = PosTextPrimary,
    primaryContainer = PosSelectedNavDark,
    onPrimaryContainer = PosTextPrimaryDark,
    secondary = PosPrimary,
    onSecondary = PosTextOnPrimary,
    secondaryContainer = PosSelectedNavDark,
    onSecondaryContainer = PosTextPrimaryDark,
    tertiary = PosPrimaryDark,
    onTertiary = PosTextOnPrimary,
    background = PosBackgroundDark,
    onBackground = PosTextPrimaryDark,
    surface = PosSurfaceDark,
    onSurface = PosTextPrimaryDark,
    surfaceVariant = PosElevatedSurfaceDark,
    onSurfaceVariant = PosTextSecondaryDark,
    surfaceContainerLowest = PosBackgroundDark,
    surfaceContainerLow = PosSurfaceDark,
    surfaceContainer = PosPrimaryDeep,
    surfaceContainerHigh = PosElevatedSurfaceDark,
    surfaceContainerHighest = PosBorderDark,
    outline = PosBorderDark,
    outlineVariant = PosBorderDark,
    error = PosError,
    onError = Color.White
)

@Composable
fun posShellChromeColor(): Color = PosPrimaryDeep

@Composable
fun posShellContentColor(): Color = PosTextOnPrimary

@Composable
fun posShellDisabledContentColor(): Color = PosHeaderMenuDisabled

@Composable
fun posShellSelectedIndicatorColor(): Color = PosPrimary

@Composable
fun posElevatedSurfaceColor(): Color =
    if (LocalPosDarkTheme.current) PosElevatedSurfaceDark else PosSurface

@Composable
fun posSurfaceSoftColor(): Color =
    if (LocalPosDarkTheme.current) PosSurfaceDark else PosSurfaceSoft

@Composable
fun posBorderSubtleColor(): Color =
    if (LocalPosDarkTheme.current) PosBorderDark else PosBorderSubtle

@Composable
fun posChartGridLineColor(): Color =
    if (LocalPosDarkTheme.current) PosBorderDark.copy(alpha = 0.72f) else PosBorderSubtle

@Composable
fun posChartBarColor(): Color =
    if (LocalPosDarkTheme.current) PosAccentGreen else PosStatSalesTint

@Composable
fun posChartBarHighlightColor(): Color =
    if (LocalPosDarkTheme.current) PosAccentLight else PosPrimary

@Composable
fun posActiveMenuColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosPrimaryLight

@Composable
fun posBrandAccentColor(): Color =
    if (LocalPosDarkTheme.current) PosAccentLight else PosPrimary

@Composable
fun posBrandIdentityColor(): Color = PosPrimaryDark

@Composable
fun posSelectedNavContentColor(): Color =
    if (LocalPosDarkTheme.current) PosTextPrimaryDark else PosTextPrimary

@Composable
fun posStatIconColors(
    lightContainer: Color,
    lightTint: Color
): Pair<Color, Color> = if (LocalPosDarkTheme.current) {
    lightTint.copy(alpha = 0.20f) to lerp(lightTint, Color.White, 0.35f)
} else {
    lightContainer to lightTint
}

@Composable
fun posPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = PosPrimary,
    contentColor = PosTextOnPrimary,
    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
)

@Composable
fun posFilterChipColors(): SelectableChipColors {
    val isDark = LocalPosDarkTheme.current
    return FilterChipDefaults.filterChipColors(
        containerColor = if (isDark) PosSurfaceDark else PosSurface,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = if (isDark) PosSelectedNavDark else PosPrimaryLight,
        selectedLabelColor = if (isDark) PosTextPrimaryDark else PosTextPrimary,
        selectedLeadingIconColor = if (isDark) PosAccentLight else PosPrimary,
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
    selectedBorderColor = if (LocalPosDarkTheme.current) PosAccentLight else PosPrimary,
    selectedBorderWidth = 1.5.dp,
    borderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
)

@Composable
fun posOutlinedTextFieldColors(): TextFieldColors {
    val isDark = LocalPosDarkTheme.current
    val inputBg = if (isDark) PosSurfaceDark else PosSurface
    val accent = posBrandAccentColor()
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = inputBg,
        unfocusedContainerColor = inputBg,
        errorContainerColor = inputBg,
        focusedBorderColor = accent,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = accent,
        focusedTrailingIconColor = accent,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = accent
    )
}

@Composable
fun posDropdownMenuContainerColor(): Color = posElevatedSurfaceColor()

@Composable
fun posDropdownMenuBorder(): BorderStroke =
    BorderStroke(1.dp, if (LocalPosDarkTheme.current) PosBorderDark else PosPrimaryDark.copy(alpha = 0.20f))

@Composable
fun posDropdownItemSelectedContainerColor(): Color =
    if (LocalPosDarkTheme.current) {
        lerp(PosElevatedSurfaceDark, PosAccentLight, 0.18f)
    } else {
        PosPrimaryLight
    }

@Composable
fun posDropdownItemTextColor(selected: Boolean): Color {
    val isDark = LocalPosDarkTheme.current
    return when {
        !isDark && selected -> PosPrimaryDark
        !isDark -> PosTextPrimary
        selected -> PosAccentLight
        else -> PosTextPrimaryDark
    }
}

@Composable
fun posDropdownItemColors(selected: Boolean): MenuItemColors {
    val isDark = LocalPosDarkTheme.current
    val textInk = posDropdownItemTextColor(selected = selected)
    val iconInk = when {
        !isDark && selected -> PosPrimary
        !isDark -> PosPrimaryDark
        else -> PosAccentLight
    }
    val disabledInk = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    return MenuDefaults.itemColors(
        textColor = textInk,
        leadingIconColor = iconInk,
        trailingIconColor = iconInk,
        disabledTextColor = disabledInk,
        disabledLeadingIconColor = disabledInk,
        disabledTrailingIconColor = disabledInk
    )
}

@Composable
fun posInfoSoftContainerColor(): Color =
    if (LocalPosDarkTheme.current) PosSelectedNavDark else PosPrimarySoft

@Composable
fun posInfoBorderColor(): Color =
    if (LocalPosDarkTheme.current) PosAccentLight.copy(alpha = 0.55f) else PosBorderSubtle

@Composable
fun posSuccessInkColor(): Color =
    if (LocalPosDarkTheme.current) lerp(PosSuccess, Color.White, 0.38f) else PosSuccess

@Composable
fun posWarningInkColor(): Color =
    if (LocalPosDarkTheme.current) {
        lerp(PosWarning, Color.White, 0.32f)
    } else {
        lerp(PosWarning, Color.Black, 0.28f)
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
    themeMode: PosThemeMode = PosThemeMode.LIGHT,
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
