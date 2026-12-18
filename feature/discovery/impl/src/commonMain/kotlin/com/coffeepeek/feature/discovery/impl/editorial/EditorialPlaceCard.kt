package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.impl.ui.ShopRow
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialPlaceCard(
    place: EditorialCollectionPlace, state: EditorialState, host: DiscoveryHost,
    onAction: (EditorialAction) -> Unit, modifier: Modifier = Modifier,
) {
    val address = listOfNotNull(place.cityName?.takeIf { state.detail?.summary?.scope == EditorialCollectionScope.Global },
        place.shop.address).joinToString(" · ").ifBlank { null }
    ShopRow(place.shop.copy(address = address), host, place.shop.id in state.favoritePending || state.isRefreshing,
        null, { onAction(EditorialAction.OpenShop(place.shop.id)) },
        { onAction(EditorialAction.Favorite(place.shop.id)) }, modifier = modifier,
        statusKnown = place.isOpen != null, supportingText = place.note, detailsOnPhoto = true)
}

@Composable
private fun EditorialPlacePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    EditorialPlaceCard(EditorialCollectionPlace(ShopSummary("coffee", "Coffee shop with a very long name", rating = 4.9,
        checkInCount = 8, address = "21 Volodarskogo St"), "Minsk", "Try the seasonal filter."),
        EditorialState(EditorialPlacement.Detail, detail = EditorialCollectionDetail(editorialPreviewSummary(), emptyList())),
        DiscoveryHost(), {}, Modifier.width(380.dp).padding(16.dp))
}
@Preview @Composable private fun EditorialPlaceLightPreview() = EditorialPlacePreview(false)
@Preview @Composable private fun EditorialPlaceDarkPreview() = EditorialPlacePreview(true)
