package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

// Light Theme — Glacier Mist & Mineral Aqua (soft slate-mist, never pure white)
val HydroAccent = Color(0xFF007EA8)
val HydroOnAccent = Color(0xFFF2F8FC)
val HydroAccentSoft = Color(0xFFC2E5F4)
val HydroOnAccentSoft = Color(0xFF05364A)

val MistBackground = Color(0xFFDCE6EE)
val MistSurface = Color(0xFFEAF1F6)
val MistSurfaceVariant = Color(0xFFCFDDE8)
val MistOnSurface = Color(0xFF142330)
val MistOnSurfaceVariant = Color(0xFF476075)
val MistOutline = Color(0xFFAFC4D6)

// Deep navy dark palette
val InkBlack = Color(0xFF0B1218)
val Carbon = Color(0xFF121F28)
val CarbonRaised = Color(0xFF1B2B36)
val CarbonHighest = Color(0xFF263B48)
val PaperWhite = Color(0xFFEAF4F8)
val SoftSilver = Color(0xFFB3C6D0)
val Pewter = Color(0xFF8197A4)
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
