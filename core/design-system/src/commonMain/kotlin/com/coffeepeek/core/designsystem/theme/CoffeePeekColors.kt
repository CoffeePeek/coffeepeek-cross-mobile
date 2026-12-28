package com.coffeepeek.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Shared values come from [CoffeePeekTokens]; literals here exist only on Android. */
object CoffeePeekColors {

    // ── Brand ─────────────────────────────────────────────────────────────────
    val Primary        = CoffeePeekTokens.Dark.accent
    val SwitchCheckedThumbLight = Color(0xFF684900)
    val SwitchCheckedTrackDark = Color(0xFF9A7A28)
    val SwitchCheckedThumbDark = Color(0xFFFFF7D6)

    val GoldWarmSoft   = Color(0xFFF8F1DD)

    // ── Semantic ──────────────────────────────────────────────────────────────
    val Success        = CoffeePeekTokens.Dark.success
    val SuccessTextLight = CoffeePeekTokens.Light.successText
    val ErrorTextLight = CoffeePeekTokens.Light.error
    val ErrorTextDark = CoffeePeekTokens.Dark.error
    val Danger = CoffeePeekTokens.Dark.danger
    val OnDanger = CoffeePeekTokens.Dark.onDanger
    // Positive affinity has its own semantic role, using brand gold rather than error red.
    val Like           = Primary
    val Overlay = Color(0x80000000)
    val PhotoBadgeOverlay = CoffeePeekTokens.Dark.photoBadge

    // ── Light palette ─────────────────────────────────────────────────────────
    val LightBackground    = CoffeePeekTokens.Light.background
    val LightSurface       = CoffeePeekTokens.Light.surface
    val LightSurfaceAlt    = Color(0xFFF9F8F6)
    val LightBadge         = Color(0xFFF3F4F6)
    val LightTextPrimary   = CoffeePeekTokens.Light.text
    val LightTextSecondary = CoffeePeekTokens.Light.textSecondary
    val LightTextOnPrimary = CoffeePeekTokens.Light.onAccent
    val LightSecondary     = CoffeePeekTokens.Light.accentText
    val LightBorder        = CoffeePeekTokens.Light.border
    val LightBorderSubtle  = Color(0xFFE5E1DA)

    // ── Dark palette ──────────────────────────────────────────────────────────
    val DarkBackground    = CoffeePeekTokens.Dark.background
    val DarkSurface       = CoffeePeekTokens.Dark.surface
    val DarkTextPrimary   = CoffeePeekTokens.Dark.text
    val DarkTextSecondary = CoffeePeekTokens.Dark.textSecondary
    val DarkTextOnPrimary = CoffeePeekTokens.Dark.onAccent
    val DarkBorder        = CoffeePeekTokens.Dark.border
    val DarkBorderHover   = Color(0xFF4A3D35)
}
