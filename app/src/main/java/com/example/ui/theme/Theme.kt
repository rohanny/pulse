package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = AquaGlow,
    onPrimary = OnSilver,
    primaryContainer = Color(0xFF164958),
    onPrimaryContainer = OnSlateGray,
    secondary = Color(0xFF9EDCE5),
    onSecondary = InkBlack,
    secondaryContainer = CarbonHighest,
    onSecondaryContainer = PaperWhite,
    tertiary = SeafoamMint,
    onTertiary = InkBlack,
    background = InkBlack,
    onBackground = PaperWhite,
    surface = Carbon,
    onSurface = PaperWhite,
    surfaceVariant = CarbonRaised,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = InkBlack,
    surfaceContainerLow = Carbon,
    surfaceContainer = androidx.compose.ui.graphics.Color(0xFF202020),
    surfaceContainerHigh = CarbonRaised,
    surfaceContainerHighest = CarbonHighest,
    surfaceBright = CarbonHighest,
    surfaceDim = InkBlack,
    surfaceTint = Silver,
    outline = Pewter,
    outlineVariant = CarbonHighest,
    inverseSurface = PaperWhite,
    inverseOnSurface = InkBlack,
    inversePrimary = SlateGray
)

private val LightColorScheme = lightColorScheme(
    primary = HydroAccent,
    onPrimary = HydroOnAccent,
    primaryContainer = HydroAccentSoft,
    onPrimaryContainer = HydroOnAccentSoft,
    secondary = HydroAccent,
    onSecondary = HydroOnAccent,
    secondaryContainer = MistSurfaceVariant,
    onSecondaryContainer = MistOnSurface,
    tertiary = SeafoamMint,
    background = MistBackground,
    onBackground = MistOnSurface,
    surface = MistSurface,
    onSurface = MistOnSurface,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = MistOnSurfaceVariant,
    outline = MistOutline,
    error = CoralAlert
)

val PulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class PulseColorTheme(
    val label: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val containerLight: Color,
    val containerDark: Color
) {
    OCEAN("Ocean", Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFFE0F2FE), Color(0xFF0C4A6E)),
    AQUA("Aqua", Color(0xFF0D9488), Color(0xFF2DD4BF), Color(0xFFCCFBF1), Color(0xFF134E4A)),
    EMERALD("Emerald", Color(0xFF059669), Color(0xFF34D399), Color(0xFFD1FAE5), Color(0xFF064E3B)),
    INDIGO("Indigo", Color(0xFF4F46E5), Color(0xFF818CF8), Color(0xFFE0E7FF), Color(0xFF312E81)),
    VIOLET("Violet", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFEDE9FE), Color(0xFF4C1D95));

    companion object {
        fun safeFromString(raw: String?): PulseColorTheme =
            entries.firstOrNull { it.name == raw } ?: OCEAN
    }
}

@Composable
fun PulseTheme(
    textScale: Float = 0.90f,
    themeMode: String = AppThemeMode.SYSTEM.name,
    colorTheme: PulseColorTheme = PulseColorTheme.OCEAN,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (AppThemeMode.safeFromString(themeMode)) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val colorScheme = baseScheme.copy(
        primary = if (darkTheme) colorTheme.primaryDark else colorTheme.primaryLight,
        primaryContainer = if (darkTheme) colorTheme.containerDark else colorTheme.containerLight,
        onPrimaryContainer = if (darkTheme) Color.White else colorTheme.primaryLight
    )

    val typography = remember(textScale) { buildPulseTypography(textScale) }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = PulseShapes,
            content = {
                CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colorScheme.onBackground, content = content)
            }
        )
    }
}


