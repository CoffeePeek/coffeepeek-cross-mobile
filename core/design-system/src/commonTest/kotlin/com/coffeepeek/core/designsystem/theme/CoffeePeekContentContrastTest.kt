package com.coffeepeek.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

class CoffeePeekContentContrastTest {
    @Test fun primaryIsReadableOnDarkThemeSurfaces() {
        with(CoffeePeekDarkColorScheme) {
            listOf(background, surface, surfaceVariant).forEach { assertContrast(primary, it, 4.5f) }
        }
    }

    @Test fun filledBrandControlsKeepReadableDarkLabels() {
        assertContrast(CoffeePeekColors.LightTextOnPrimary, CoffeePeekColors.Primary, 4.5f)
        assertContrast(CoffeePeekColors.DarkTextOnPrimary, CoffeePeekColors.Primary, 4.5f)
    }

    private fun assertContrast(foreground: Color, background: Color, minimum: Float) {
        val high = maxOf(foreground.luminance(), background.luminance())
        val low = minOf(foreground.luminance(), background.luminance())
        val ratio = (high + 0.05f) / (low + 0.05f)
        assertTrue(ratio >= minimum, "Contrast $ratio is below $minimum: $foreground on $background")
    }

}
