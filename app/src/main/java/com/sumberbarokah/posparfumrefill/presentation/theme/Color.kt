package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.ui.graphics.Color

// Single source of truth for Classic Jade (Dark) & Imperial Jade (Light) tokens
// (docs/04-UI-UX-DESIGN.md Sections 2.1, 2.6, 2.7)

// Header, TopAppBar, Bottom Navigation, and NavigationRail (Jade brand identity)
val PosHeaderJadeDark = Color(0xFF00A86B)      // Classic Jade (Dark header/menu)
val PosHeaderJadeLight = Color(0xFF00A878)     // Imperial Jade (Light header/menu)
val PosHeaderMenuContent = Color(0xFFFFFFFF)   // All header/menu text & icons
val PosHeaderMenuDisabled = Color(0xFFD7E9E1)  // Disabled header/menu text & icons

// Buttons & interactive highlights
val PosPrimaryAction = Color(0xFF047857)       // Primary button background
val PosPrimaryActionText = Color(0xFFFFFFFF)   // Primary button text/icon
val PosSelectionAccent = Color(0xFFA8E6CF)     // Highlight accent & dark-mode interactive accent
val PosSelectionText = Color(0xFF123D2D)       // High-contrast ink on light Jade highlights

// Selected content surfaces
val PosSelectedNavLight = Color(0xFFD9EADF)
val PosSelectedNavDark = Color(0xFF285344)

// Light content area
val PosBackgroundLight = Color(0xFFF3F7F1)
val PosSurfaceLight = Color(0xFFE1EEE5)
val PosElevatedSurfaceLight = Color(0xFFFFFFFF)
val PosTextPrimaryLight = Color(0xFF252525)
val PosTextSecondaryLight = Color(0xFF666666)
val PosBorderLight = Color(0xFFC4D9CA)

// Dark content area
val PosBackgroundDark = Color(0xFF102A24)
val PosSurfaceDark = Color(0xFF193A30)
val PosElevatedSurfaceDark = Color(0xFF285344)
val PosTextPrimaryDark = Color(0xFFF5F5F5)
val PosTextSecondaryDark = Color(0xFFC4D0CA)
val PosBorderDark = Color(0xFF386B57)

// Semantic status tokens (preserved distinct from brand)
val PosSuccess = Color(0xFF16865B)
val PosWarning = Color(0xFFB7791F)
val PosError = Color(0xFFC93636)
