package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.ui.graphics.Color

// Single source of truth for Emerald Luxe brand tokens (docs/04-UI-UX-DESIGN.md Section 2.1)
val BrandEmeraldDeep = Color(0xFF123F36)  // Brand identity, logo, OWNER badge anchor
val BrandEmerald = Color(0xFF176B58)      // Primary action, active interaction
val BrandSage = Color(0xFFA8C9B7)         // Supporting soft accent & dark-mode ink accent

// Active navigation surfaces
val PosSelectedNavLight = Color(0xFFD4E5DA)
val PosSelectedNavDark = Color(0xFF30483A)

// Light theme (Ivory + Crisp White + Emerald Luxe)
val PosBackgroundLight = Color(0xFFF3F3EA)
val PosSurfaceLight = Color(0xFFFFFFFF)
val PosShellChromeLight = Color(0xFFE5EDE7)    // Header & Bottom navigation Light
val PosSurfaceVariantLight = Color(0xFFEBF0EC) // Subtle neutral-sage tint
val PosTextPrimaryLight = Color(0xFF1B2822)
val PosTextSecondaryLight = Color(0xFF627168)
val PosBorderLight = Color(0xFFDCE5DE)

// Dark theme (Green-Charcoal + Emerald Luxe)
val PosBackgroundDark = Color(0xFF141B18)
val PosSurfaceDark = Color(0xFF1D2822)
val PosShellChromeDark = Color(0xFF202D26)     // Header & Bottom navigation Dark
val PosSurfaceVariantDark = Color(0xFF25342C)  // Subtle raised dark surface
val PosTextPrimaryDark = Color(0xFFF1F5F1)
val PosTextSecondaryDark = Color(0xFFB8C7BD)
val PosBorderDark = Color(0xFF3A4B40)

// Semantic status tokens (preserved distinct from brand)
val PosSuccess = Color(0xFF16865B)
val PosWarning = Color(0xFFB7791F)
val PosError = Color(0xFFC93636)
