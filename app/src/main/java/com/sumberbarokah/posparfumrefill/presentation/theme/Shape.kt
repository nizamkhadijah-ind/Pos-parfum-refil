package com.sumberbarokah.posparfumrefill.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Elegant Green Shape Tokens
val PosCardMainRadius = 18.dp
val PosCardStatRadius = 18.dp
val PosSearchBarRadius = 16.dp
val PosCtaRadius = 16.dp
val PosIconContainerRadius = 14.dp
val PosDialogRadius = 22.dp

val PosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(PosIconContainerRadius),
    medium = RoundedCornerShape(PosCardStatRadius),
    large = RoundedCornerShape(PosCardMainRadius),
    extraLarge = RoundedCornerShape(PosDialogRadius)
)
