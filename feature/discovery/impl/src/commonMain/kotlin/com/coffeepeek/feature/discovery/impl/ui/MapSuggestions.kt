package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImage
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.component.CoffeePeekShimmer
import com.coffeepeek.core.designsystem.component.coffeePeekCardBorder
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.CoffeeWave
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.map.SUGGESTION_COUNT
import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_loading
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_search_empty
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_search_failed
import com.coffeepeek.feature.discovery.impl.resources.discovery_wave_value
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val ThumbnailSize = 48.dp

/** Search results over the map. Loading, messages and shops share one row shape, so typing does not make the panel jump. */
@Composable
internal fun MapSuggestions(state: MapState, onSelect: (String) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
        color = MaterialTheme.colorScheme.surface, border = coffeePeekCardBorder(), shadowElevation = 6.dp) {
        when {
            state.isSearchLoading -> SuggestionsLoading()
            state.searchFailed -> SuggestionMessage(Res.string.discovery_map_search_failed)
            state.suggestions.isEmpty() -> SuggestionMessage(Res.string.discovery_map_search_empty)
            else -> Column {
                state.suggestions.forEachIndexed { index, shop ->
                    if (index > 0) SuggestionDivider()
                    SuggestionShop(shop, state.userLocation) { onSelect(shop.id) }
                }
            }
        }
    }
}

@Composable
private fun SuggestionShop(shop: ShopSummary, location: Coordinates?, onClick: () -> Unit) {
    SuggestionRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        val photo = shop.photoUrl
        val thumbnail = Modifier.size(ThumbnailSize).clip(RoundedCornerShape(CoffeePeekDimens.radiusMd))
        if (photo.isNullOrBlank()) CoffeePeekImagePlaceholder(thumbnail, labelSize = 6.sp)
        else CoffeePeekBrandedImage(photo, thumbnail, null, placeholderLabelSize = 6.sp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(shop.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(suggestionDetails(shop, location), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        shop.rating?.takeIf { it > 0 }?.let { SuggestionRating(it) }
    }
}

/** Never blank: the kind stands in when the shop has no distance, wave or address. */
@Composable
private fun suggestionDetails(shop: ShopSummary, location: Coordinates?): String {
    val meters = shop.distanceMeters ?: location?.let { user -> shop.coordinates?.let { distanceMeters(user, it) } }
    val parts = listOfNotNull(
        meters?.let { distanceLabel(it) },
        shop.coffeeWave?.let { stringResource(Res.string.discovery_wave_value, it.level) },
        shop.address?.takeIf(String::isNotBlank),
    )
    return if (parts.isEmpty()) shopKindLabel(shop.kind) else parts.joinToString(" · ")
}

@Composable
private fun SuggestionRating(rating: Double) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
        CoffeePeekIcon(CoffeePeekIcons.StarFilled, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        Text(oneDecimal(rating), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SuggestionsLoading() {
    val loading = stringResource(Res.string.discovery_loading)
    Column(Modifier.semantics { contentDescription = loading; liveRegion = LiveRegionMode.Polite }) {
        repeat(SUGGESTION_COUNT) { index ->
            if (index > 0) SuggestionDivider()
            SuggestionRow {
                CoffeePeekShimmer(Modifier.size(ThumbnailSize))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SuggestionPlaceholder(MaterialTheme.typography.titleSmall, 132.dp)
                    SuggestionPlaceholder(MaterialTheme.typography.bodySmall, 188.dp)
                }
            }
        }
    }
}

@Composable
private fun SuggestionPlaceholder(style: TextStyle, width: Dp) {
    Box(Modifier.width(width)) {
        Text(" ", style = style, maxLines = 1)
        CoffeePeekShimmer(Modifier.matchParentSize().padding(vertical = 3.dp), RoundedCornerShape(CoffeePeekDimens.spacing1))
    }
}

@Composable
private fun SuggestionMessage(text: StringResource) {
    SuggestionRow(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        CoffeePeekIcon(CoffeePeekIcons.Search, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(text), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SuggestionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = CoffeePeekDimens.spacing3, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3), content = content)
}

@Composable
private fun SuggestionDivider() = HorizontalDivider(
    Modifier.padding(start = CoffeePeekDimens.spacing3 * 2 + ThumbnailSize), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun MapSuggestionsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val shops = listOf(
        ShopSummary("a", "Coffee shop with quite a long name", rating = 4.7, address = "20 Petra Mstislavtsa St",
            coffeeWave = CoffeeWave.Third, distanceMeters = 850.0),
        ShopSummary("b", "Cafe"),
    )
    Column(Modifier.width(340.dp), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        MapSuggestions(MapState(suggestions = shops)) {}
        MapSuggestions(MapState(isSearchLoading = true)) {}
        MapSuggestions(MapState()) {}
        MapSuggestions(MapState(searchFailed = true)) {}
    }
}
@Preview @Composable private fun MapSuggestionsLightPreview() = MapSuggestionsPreview(false)
@Preview @Composable private fun MapSuggestionsDarkPreview() = MapSuggestionsPreview(true)
