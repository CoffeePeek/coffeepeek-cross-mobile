package com.coffeepeek.feature.discovery.impl.ui


import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_kind_cafe
import com.coffeepeek.feature.discovery.impl.resources.discovery_kind_coffee_bar
import com.coffeepeek.feature.discovery.impl.resources.discovery_kind_specialty
import com.coffeepeek.feature.discovery.impl.resources.discovery_quick_favorites
import com.coffeepeek.feature.discovery.impl.resources.discovery_quick_nearby
import com.coffeepeek.feature.discovery.impl.resources.discovery_quick_new
import com.coffeepeek.feature.discovery.impl.resources.discovery_quick_open
import com.coffeepeek.feature.discovery.impl.resources.discovery_quick_visited
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekFilterChip
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.CoffeePeekMapIcon
import com.coffeepeek.core.designsystem.icons.coffeePeekMapIconPainter
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.DiscoveryFilters
import com.coffeepeek.feature.discovery.domain.model.ShopKind
import com.coffeepeek.feature.discovery.impl.search.SearchAction
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** [placesFirst] is the map's order: what kind of place comes before the narrower conditions. */
@Composable
internal fun DiscoveryQuickFilters(
    filters: DiscoveryFilters, onAction: (SearchAction) -> Unit, modifier: Modifier = Modifier, placesFirst: Boolean = false,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = CoffeePeekDimens.spacing4, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (placesFirst) placeFilters(filters, onAction)
        item { CoffeePeekFilterChip(stringResource(Res.string.discovery_quick_nearby), filters.nearbyOnly, { onAction(SearchAction.ToggleNearby) }, leadingIcon = CoffeePeekIcons.Distance) }
        item { CoffeePeekFilterChip(stringResource(Res.string.discovery_quick_open), filters.openOnly, { onAction(SearchAction.ToggleOpen) }, leadingIcon = CoffeePeekIcons.Time) }
        item { CoffeePeekFilterChip(stringResource(Res.string.discovery_quick_new), filters.newOnly, { onAction(SearchAction.ToggleNew) }, leadingIcon = CoffeePeekIcons.Sparkle) }
        item { CoffeePeekFilterChip(stringResource(Res.string.discovery_quick_visited), filters.visitedOnly, { onAction(SearchAction.ToggleVisited) }, leadingIcon = CoffeePeekIcons.CheckCircle) }
        if (!placesFirst) placeFilters(filters, onAction)
    }
}

private fun LazyListScope.placeFilters(filters: DiscoveryFilters, onAction: (SearchAction) -> Unit) {
    item { CoffeePeekFilterChip(stringResource(Res.string.discovery_quick_favorites), filters.favoritesOnly, { onAction(SearchAction.ToggleFavorites) }, leadingIcon = CoffeePeekIcons.Favorite) }
    items(ShopKind.entries) { kind ->
        CoffeePeekFilterChip(stringResource(kind.label()), filters.kind == kind,
            { onAction(SearchAction.SetKind(kind.takeUnless { filters.kind == it })) },
            leadingPainter = coffeePeekMapIconPainter(kind.mapIcon()))
    }
}

private fun ShopKind.mapIcon() = when (this) {
    ShopKind.Specialty -> CoffeePeekMapIcon.Specialty
    ShopKind.CoffeeBar -> CoffeePeekMapIcon.CoffeeShop
    ShopKind.Cafe -> CoffeePeekMapIcon.Cafe
}

private fun ShopKind.label() = when (this) {
    ShopKind.Specialty -> Res.string.discovery_kind_specialty
    ShopKind.CoffeeBar -> Res.string.discovery_kind_coffee_bar
    ShopKind.Cafe -> Res.string.discovery_kind_cafe
}

@Composable
private fun DiscoveryQuickFiltersPreviewContent(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column {
        DiscoveryQuickFilters(DiscoveryFilters(openOnly = true), onAction = {})
        DiscoveryQuickFilters(DiscoveryFilters(favoritesOnly = true), onAction = {}, placesFirst = true)
    }
}

@Preview @Composable private fun DiscoveryQuickFiltersPreview() = DiscoveryQuickFiltersPreviewContent(false)
@Preview @Composable private fun DiscoveryQuickFiltersDarkPreview() = DiscoveryQuickFiltersPreviewContent(true)
