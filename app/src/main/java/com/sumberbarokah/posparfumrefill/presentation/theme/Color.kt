package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.ui.graphics.Color

// Single source of truth for the Elegant Green Design System
// Identity: Emerald primary, warm off-white app canvas, deep forest header/nav, bright positive accents.

// A. Brand & Identity
val PosPrimary = Color(0xFF0B5E3B)             // Primary brand & main CTA
val PosPrimaryDark = Color(0xFF084B32)         // Header dark emerald
val PosPrimaryDeep = Color(0xFF063B2B)         // Bottom navigation & header gradient end
val PosPrimaryLight = Color(0xFFE4F3EA)        // Selected item background
val PosPrimarySoft = Color(0xFFF0F7F2)         // Soft green accent area
val PosAccentGreen = Color(0xFF22C55E)         // Bright CTA / active status indicator
val PosAccentLight = Color(0xFF86E5AA)         // Secondary positive accent

// B. Backgrounds & Surfaces (Light)
val PosAppBackground = Color(0xFFF5F6F2)       // Warm off-white main canvas
val PosSurface = Color(0xFFFFFFFF)             // Cards and primary panels
val PosSurfaceSoft = Color(0xFFF8FAF8)         // Secondary subtle surface
val PosSurfaceSelected = Color(0xFFEAF5EE)     // Selected surface highlight
val PosBorderSubtle = Color(0xFFE7ECE8)        // Card & divider hairline border
val PosChartGridLine = Color(0xFFE9EEEA)       // Minimalist chart horizontal gridlines

// C. Text
val PosTextPrimary = Color(0xFF17251D)         // Titles and primary body ink
val PosTextSecondary = Color(0xFF68766D)       // Supporting captions
val PosTextMuted = Color(0xFF98A39B)           // Placeholders and muted hints
val PosTextOnPrimary = Color(0xFFFFFFFF)       // Text/icons on dark green surfaces

// D. Semantic Status
val PosSuccess = Color(0xFF16A34A)
val PosWarning = Color(0xFFF59E0B)
val PosError = Color(0xFFDC2626)
val PosInfo = Color(0xFF2563EB)

// E. Dashboard Statistic Card Icon & Chart Tokens
val PosStatSalesContainer = Color(0xFFDDF5E7)
val PosStatSalesTint = Color(0xFF0B9B59)
val PosStatTxContainer = Color(0xFFE1F0FA)
val PosStatTxTint = Color(0xFF2385CE)
val PosStatCustomerContainer = Color(0xFFFFF0DA)
val PosStatCustomerTint = Color(0xFFE99527)
val PosStatStockContainer = Color(0xFFF0E7FC)
val PosStatStockTint = Color(0xFF8854C7)

// F. Dark Mode Elegant Green Surfaces
val PosBackgroundDark = Color(0xFF0D1B15)
val PosSurfaceDark = Color(0xFF14281F)
val PosElevatedSurfaceDark = Color(0xFF1B3328)
val PosTextPrimaryDark = Color(0xFFF1F5F2)
val PosTextSecondaryDark = Color(0xFFB5C4BA)
val PosBorderDark = Color(0xFF29493A)
val PosSelectedNavDark = Color(0xFF1F3D2F)

// Backward-compatible semantic aliases shared across existing workspace modules
val PosHeaderJadeDark = PosPrimaryDeep
val PosHeaderJadeLight = PosPrimaryDark
val PosHeaderMenuContent = PosTextOnPrimary
val PosHeaderMenuDisabled = Color(0xFFD7E9E1)

val PosPrimaryAction = PosPrimary
val PosPrimaryActionText = PosTextOnPrimary
val PosSelectionAccent = PosAccentLight
val PosSelectionText = PosTextPrimary

val PosSelectedNavLight = PosSurfaceSelected
val PosBackgroundLight = PosAppBackground
val PosSurfaceLight = PosSurface
val PosElevatedSurfaceLight = PosSurface
val PosTextPrimaryLight = PosTextPrimary
val PosTextSecondaryLight = PosTextSecondary
val PosBorderLight = PosBorderSubtle
