package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class NoirThemeTest {
    @Test fun restoresNoirAndLegacyEmerald() {
        assertEquals(PulseColorTheme.NOIR, PulseColorTheme.safeFromString("EMERALD"))
        assertEquals(PulseColorTheme.NOIR, PulseColorTheme.safeFromString("NOIR"))
        assertEquals(PulseColorTheme.OCEAN, PulseColorTheme.safeFromString(null))
    }

    @Test fun noirReversesInkAndPaperWithoutTintingSurfaces() {
        for (dark in listOf(false, true)) {
            val colors = noirScheme(dark)
            assertEquals(if (dark) Color.White else Color.Black, colors.primary)
            assertEquals(if (dark) Color.Black else Color.White, colors.onPrimary)
            for (tone in listOf(colors.background, colors.surface, colors.primaryContainer,
                colors.secondary, colors.tertiary, colors.outline, colors.onSurfaceVariant)) {
                assertEquals(tone.red, tone.green, 0f)
                assertEquals(tone.red, tone.blue, 0f)
            }
        }
    }
}
