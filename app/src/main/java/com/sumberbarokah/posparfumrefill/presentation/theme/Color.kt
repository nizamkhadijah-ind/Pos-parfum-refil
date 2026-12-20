package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.ui.graphics.Color

// Single source of truth for Royal Plum brand tokens
val BrandPlum = Color(0xFF402344)       // Brand Plum primary identity
val BrandPlumDeep = Color(0xFF2B1832)   // Dark anchor & pressed state
val BrandOrchid = Color(0xFF9A6AC2)     // Orchid interaction accent
val BrandOrchidSoft = Color(0xFFE9DDF2) // Soft orchid accent surface (Light)

// Active navigation surfaces
val PosSelectedNavLight = Color(0xFFE5D8ED)
val PosSelectedNavDark = Color(0xFF40304D)

// Light theme (Porcelain-Lilac + Royal Plum)
val PosBackgroundLight = Color(0xFFF7F4F8)
val PosSurfaceLight = Color(0xFFFFFFFF)
val PosShellChromeLight = Color(0xFFEFE8F2) // Header & Bottom navigation Light
val PosSurfaceVariantLight = Color(0xFFF1ECF4)
val PosTextPrimaryLight = Color(0xFF241D27)
val PosTextSecondaryLight = Color(0xFF6E6572)
val PosBorderLight = Color(0xFFE4DCE8)

// Dark theme (Charcoal-Plum + Royal Plum / Orchid)
val PosBackgroundDark = Color(0xFF17131B)
val PosSurfaceDark = Color(0xFF211B27)
val PosShellChromeDark = Color(0xFF292131)  // Header & Bottom navigation Dark
val PosSurfaceVariantDark = Color(0xFF2E2636)
val PosTextPrimaryDark = Color(0xFFF7F1FA)
val PosTextSecondaryDark = Color(0xFFC4B8CC)
val PosBorderDark = Color(0xFF44394B)

// Semantic status tokens (preserved distinct from brand)
val PosSuccess = Color(0xFF16865B)
val PosWarning = Color(0xFFB7791F)
val PosError = Color(0xFFC93636)
