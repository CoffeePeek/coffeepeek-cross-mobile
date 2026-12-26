// Generated from core/design-system/tokens.json by core/design-system/tools/generate_tokens.py. Do not edit.
package com.coffeepeek.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Size and line height in sp, weight as a CSS number. */
data class CoffeePeekTextToken(val size: Int, val lineHeight: Int, val weight: Int)

/** One set of values for the site, Android and iOS. */
object CoffeePeekTokens {
    const val NAME = "coffeepeek."

    object Light {
        val background = Color(0xFFFAFAF9)
        val surface = Color(0xFFFFFFFF)
        val border = Color(0xFFE7E5E4)
        val text = Color(0xFF1C1917)
        val textSecondary = Color(0xFF6B655F)
        val accent = Color(0xFFFACC15)
        val accentPressed = Color(0xFFEAB308)
        val accentText = Color(0xFF8C5A00)
        val onAccent = Color(0xFF1A1412)
        val success = Color(0xFF22C55E)
        val successText = Color(0xFF166534)
        val error = Color(0xFFB91C1C)
        val danger = Color(0xFFB91C1C)
        val onDanger = Color(0xFFFFFFFF)
        val photoBadge = Color(0xAD000000)
        val onPhoto = Color(0xFFFFFFFF)
    }

    object Dark {
        val background = Color(0xFF1A1412)
        val surface = Color(0xFF2D241F)
        val border = Color(0xFF3D2F28)
        val text = Color(0xFFFFFFFF)
        val textSecondary = Color(0xFFA39E93)
        val accent = Color(0xFFFACC15)
        val accentPressed = Color(0xFFEAB308)
        val accentText = Color(0xFFFACC15)
        val onAccent = Color(0xFF1A1412)
        val success = Color(0xFF22C55E)
        val successText = Color(0xFF22C55E)
        val error = Color(0xFFFCA5A5)
        val danger = Color(0xFFB91C1C)
        val onDanger = Color(0xFFFFFFFF)
        val photoBadge = Color(0xAD000000)
        val onPhoto = Color(0xFFFFFFFF)
    }

    object Text {
        val title1 = CoffeePeekTextToken(34, 41, 700)
        val title2 = CoffeePeekTextToken(28, 34, 700)
        val title3 = CoffeePeekTextToken(22, 28, 700)
        val headline = CoffeePeekTextToken(17, 22, 600)
        val body = CoffeePeekTextToken(17, 24, 400)
        val callout = CoffeePeekTextToken(15, 20, 400)
        val caption = CoffeePeekTextToken(13, 18, 400)
        val small = CoffeePeekTextToken(12, 16, 500)
    }

    val spacing1 = 4.dp
    val spacing2 = 8.dp
    val spacing3 = 12.dp
    val spacing4 = 16.dp
    val spacing5 = 20.dp
    val spacing6 = 24.dp
    val spacing8 = 32.dp
    val spacing10 = 40.dp
    val spacing12 = 48.dp
    val spacing16 = 64.dp

    val radiusBadge = 8.dp
    val radiusPhoto = 12.dp
    val radiusBlock = 16.dp
    val radiusCard = 24.dp

    val control = 48.dp
    val touchTarget = 44.dp
    val touchTargetAndroid = 48.dp
}
