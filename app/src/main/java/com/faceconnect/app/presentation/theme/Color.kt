package com.faceconnect.app.presentation.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand
val Indigo = Color(0xFF5B5BF7)
val IndigoLight = Color(0xFFA5A6FF)
val IndigoContainer = Color(0xFFE6E6FF)
val IndigoDeep = Color(0xFF1E1B6E)
val Violet = Color(0xFF8B5CF6)
val Teal = Color(0xFF14B8A6)
val TealLight = Color(0xFF5EEAD4)
val Pink = Color(0xFFFF4D8D)

// Neutrals
val Paper = Color(0xFFF6F7FB)
val Mist = Color(0xFFE7E9F3)
val Ink = Color(0xFF14152B)
val Night = Color(0xFF0D0E1A)
val NightSurface = Color(0xFF171932)
val NightVariant = Color(0xFF23264A)

val SuccessGreen = Color(0xFF22C55E)
val LikeRed = Color(0xFFF43F5E)

/** The FaceConnect signature gradient (indigo → violet). */
val BrandGradient: Brush = Brush.linearGradient(listOf(Indigo, Violet))

/** Softer gradient for large backgrounds. */
val BrandGradientVertical: Brush = Brush.verticalGradient(listOf(Indigo, Violet))
