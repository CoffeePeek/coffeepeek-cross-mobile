package com.coffeepeek.feature.collections.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekCollectionCard
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.SavedCollectionSummary
import com.coffeepeek.feature.collections.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

internal val SAVED_COLLECTION_CARD_WIDTH = 216.dp

@Composable
internal fun SavedCollectionCard(value: SavedCollectionSummary, onClick: () -> Unit, modifier: Modifier = Modifier,
    image: @Composable (Modifier) -> Unit = { CoffeePeekImagePlaceholder(it) }) {
    CoffeePeekCollectionCard(value.title, stringResource(Res.string.collections_saved_count, value.itemCount),
        modifier, onClick = onClick, image = image)
}

@Composable private fun SavedCollectionCardSample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionCard(SavedCollectionSummary("sample", "Кофейни выходного дня", itemCount = 7), {}, Modifier.width(SAVED_COLLECTION_CARD_WIDTH)) {
        Box(it.background(Brush.horizontalGradient(listOf(Color(0xFFF1D5A9), Color(0xFF669A91), Color(0xFFEDDCC5)))))
    }
}
@Preview @Composable private fun SavedCollectionCardLightPreview() = SavedCollectionCardSample(false)
@Preview @Composable private fun SavedCollectionCardDarkPreview() = SavedCollectionCardSample(true)
