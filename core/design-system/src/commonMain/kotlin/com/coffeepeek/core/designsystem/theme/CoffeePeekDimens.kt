package com.coffeepeek.core.designsystem.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

object CoffeePeekDimens {

    // ── Spacing ───────────────────────────────────────────────────────────────
    val spacing1 = CoffeePeekTokens.spacing1
    val spacing2 = CoffeePeekTokens.spacing2
    val spacing3 = CoffeePeekTokens.spacing3
    val spacing4 = CoffeePeekTokens.spacing4
    val spacing5 = CoffeePeekTokens.spacing5
    val spacing6 = CoffeePeekTokens.spacing6
    val spacing8 = CoffeePeekTokens.spacing8
    val spacing10 = CoffeePeekTokens.spacing10
    val spacing12 = CoffeePeekTokens.spacing12
    val spacing16 = CoffeePeekTokens.spacing16

    // ── Border radius ─────────────────────────────────────────────────────────
    val radiusSm = CoffeePeekTokens.radiusBadge
    val radiusMd = CoffeePeekTokens.radiusPhoto
    val radiusLg = CoffeePeekTokens.radiusBlock

    // ── Button / input — one control height, pill ends ────────────────────────
    val controlHeight   = CoffeePeekTokens.control
    val minimumTouchTarget = coffeePeekMinimumTouchTarget
    val buttonHeight    = controlHeight
    val glassControlSize = minimumTouchTarget
    val buttonPaddingH  = 16.dp
    val buttonPaddingV  = 10.dp
    val buttonRadius    = buttonHeight / 2
    val buttonContentPadding = PaddingValues(horizontal = buttonPaddingH, vertical = buttonPaddingV)

    // ── Input ─────────────────────────────────────────────────────────────────
    val inputMinHeight  = controlHeight
    val inputPadding    = 16.dp
    val inputRadius     = buttonRadius
    /** Vertical padding is zero so a [controlHeight] field does not clip the text line. */
    val singleLineFieldContentPadding = PaddingValues(horizontal = inputPadding, vertical = 0.dp)

    // ── Select ────────────────────────────────────────────────────────────────
    val selectMinHeight = controlHeight
    val selectRadius    = radiusLg

    // ── Card ──────────────────────────────────────────────────────────────────
    /** Cards, sheets and dialogs. Blocks inside a card use [radiusLg]. */
    val cardRadius  = CoffeePeekTokens.radiusCard
    val cardPadding = spacing4

    // ── Settings ─────────────────────────────────────────────────────────────
    val settingsPagePadding      = 16.dp
    val settingsSectionSpacing   = 16.dp
    val settingsRowPaddingH      = 16.dp
    val settingsRowPaddingV      = 12.dp
    val settingsIconContainer    = 40.dp
    val settingsIconSize         = 22.dp
    val settingsIconRadius       = radiusMd
    val settingsDividerStart     = 68.dp

    // ── Toast ─────────────────────────────────────────────────────────────────
    val toastMinWidth = 320.dp
    val toastRadius   = radiusMd
    val toastPadding  = 16.dp

    // ── Loader ────────────────────────────────────────────────────────────────
    val loaderDefault = 48.dp
    val loaderButton  = 20.dp


}
