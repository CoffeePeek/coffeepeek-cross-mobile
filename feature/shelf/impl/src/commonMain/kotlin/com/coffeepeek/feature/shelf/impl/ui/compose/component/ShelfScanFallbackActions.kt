package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Manual paths never require downloading a scanner model. */
@Composable
internal fun ShelfScanFallbackActions(onBounds: () -> Unit, onOriginal: () -> Unit, enabled: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        ShelfSecondaryButton(stringResource(Res.string.shelf_crop_edit), onBounds, enabled = enabled)
        ShelfSecondaryButton(stringResource(Res.string.shelf_use_original), onOriginal, enabled = enabled)
    }
}

@Preview @Composable private fun ShelfFallbackLightPreview() = CoffeePeekTheme(darkTheme = false) { ShelfScanFallbackActions({}, {}) }
@Preview @Composable private fun ShelfFallbackDarkPreview() = CoffeePeekTheme(darkTheme = true) { ShelfScanFallbackActions({}, {}) }
