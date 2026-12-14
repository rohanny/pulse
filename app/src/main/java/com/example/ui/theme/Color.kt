package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

// Light Theme — Glacier Mist & Mineral Aqua
val HydroAccent = Color(0xFF007EA8)
val HydroOnAccent = Color(0xFFF2F8FC)
val HydroAccentSoft = Color(0xFFC2E5F4)
val HydroOnAccentSoft = Color(0xFF05364A)

val MistBackground = Color(0xFFF2F6FA)
val MistSurface = Color(0xFFFFFFFF)
val MistSurfaceVariant = Color(0xFFE3EDF7)
val MistOnSurface = Color(0xFF102942)
val MistOnSurfaceVariant = Color(0xFF49617A)
val MistOutline = Color(0xFFD5E1EB)

// Deep navy dark palette
val InkBlack = Color(0xFF061423)
val Carbon = Color(0xFF102438)
val CarbonRaised = Color(0xFF1B2B36)
val CarbonHighest = Color(0xFF263B48)
val PaperWhite = Color(0xFFEAF4F8)
val SoftSilver = Color(0xFFB3C6D0)
val Pewter = Color(0xFF405B73)
val Silver = Color(0xFF64D7EE)
val DarkWaterBlue = Color(0xFF31B8D4)
val OnSilver = Color(0xFF07212A)
val SlateGray = Color(0xFF194A5A)
val OnSlateGray = Color(0xFFE5F8FC)
val Platinum = Color(0xFF91E5F1)

val AquaGlow = Color(0xFF56CFE1)
val SeafoamMint = Color(0xFF10B981)
val CoralAlert = Color(0xFFE5534B)

internal val MonochromePhotoFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) }
)
