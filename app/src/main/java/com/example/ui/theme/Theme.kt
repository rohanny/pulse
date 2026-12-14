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
    OCEAN("Ocean", Color(0xFF0065B8), Color(0xFF38BDF8), Color(0xFFE0F2FE), Color(0xFF0C4A6E)),
    AQUA("Aqua", Color(0xFF00756E), Color(0xFF2DD4BF), Color(0xFFCCFBF1), Color(0xFF134E4A)),
    NOIR("Noir", Color.Black, Color.White, Color(0xFFE7E7E7), Color(0xFF303030)),
    INDIGO("Indigo", Color(0xFF4F46E5), Color(0xFF818CF8), Color(0xFFE0E7FF), Color(0xFF312E81)),
    VIOLET("Violet", Color(0xFF7C3AED), Color(0xFFA78BFA), Color(0xFFEDE9FE), Color(0xFF4C1D95));

    companion object {
        fun safeFromString(raw: String?): PulseColorTheme =
            if (raw == "EMERALD") NOIR else entries.firstOrNull { it.name == raw } ?: OCEAN
    }
}

val LocalIsNoir = staticCompositionLocalOf { false }

internal fun noirScheme(dark: Boolean): androidx.compose.material3.ColorScheme {
    val palette = PulseColorTheme.NOIR
    val ink = if (dark) palette.primaryDark else palette.primaryLight
    val paper = if (dark) palette.primaryLight else palette.primaryDark
    val panel = if (dark) Color(0xFF171717) else Color.White
    val background = if (dark) Color.Black else Color(0xFFF6F6F6)
    val muted = if (dark) Color(0xFFC2C2C2) else Color(0xFF505050)
    val raised = if (dark) palette.containerDark else palette.containerLight
    val base = if (dark) DarkColorScheme else LightColorScheme
    return base.copy(
        primary = ink, onPrimary = paper, primaryContainer = raised, onPrimaryContainer = ink,
        secondary = ink, onSecondary = paper, secondaryContainer = raised, onSecondaryContainer = ink,
        tertiary = muted, onTertiary = paper, tertiaryContainer = raised, onTertiaryContainer = ink,
        background = background, onBackground = ink, surface = panel, onSurface = ink,
        surfaceVariant = raised, onSurfaceVariant = muted, surfaceTint = ink,
        surfaceContainerLowest = paper, surfaceContainerLow = panel, surfaceContainer = panel,
        surfaceContainerHigh = raised, surfaceContainerHighest = raised,
        surfaceBright = if (dark) raised else panel, surfaceDim = if (dark) background else raised,
        outline = if (dark) Color(0xFF626262) else Color(0xFFAEAEAE), outlineVariant = raised,
        inversePrimary = paper, inverseSurface = ink, inverseOnSurface = paper,
        error = ink, onError = paper, errorContainer = raised, onErrorContainer = ink
    )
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
    val noir = colorTheme == PulseColorTheme.NOIR
    val colorScheme = if (noir) remember(darkTheme) { noirScheme(darkTheme) }
    else if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) baseScheme else baseScheme.copy(
        primary = if (darkTheme) colorTheme.primaryDark else colorTheme.primaryLight,
        primaryContainer = if (darkTheme) colorTheme.containerDark else colorTheme.containerLight,
        onPrimaryContainer = if (darkTheme) Color.White else colorTheme.primaryLight
    )

    val typography = remember(textScale) { buildPulseTypography(textScale) }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme, LocalIsNoir provides noir) {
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


