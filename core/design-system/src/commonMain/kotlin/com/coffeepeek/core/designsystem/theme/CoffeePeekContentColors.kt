package com.coffeepeek.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Accent for secondary text and icons on theme surfaces. */
val ColorScheme.coffeePeekSecondaryAccent: Color
    get() = if (surface.luminance() < 0.5f) primary else secondary

/** Fill of the open/closed badge. A closed shop is not an error, so its badge stays neutral. */
internal fun ColorScheme.coffeePeekStatusContainer(isOpen: Boolean): Color =
    if (isOpen) CoffeePeekColors.Success.copy(alpha = 0.14f) else surfaceVariant

/** Text on [coffeePeekStatusContainer]. */
internal fun ColorScheme.coffeePeekStatusForeground(isOpen: Boolean): Color = when {
    !isOpen -> onSurfaceVariant
    surface.luminance() < 0.5f -> CoffeePeekColors.Success
    else -> CoffeePeekColors.SuccessTextLight
}
