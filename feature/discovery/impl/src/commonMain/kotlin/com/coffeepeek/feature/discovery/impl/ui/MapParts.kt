package com.coffeepeek.feature.discovery.impl.ui


import com.coffeepeek.core.designsystem.resources.LocalCoffeePeekLanguageTag
import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_carousel_position
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_zone_close
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_zone_shops_few
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_zone_shops_many
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_zone_shops_one
import com.coffeepeek.feature.discovery.impl.resources.discovery_map_zone_show_shops
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.coffeepeek.core.designsystem.component.CoffeePeekFilledButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.coffeepeek.core.designsystem.component.CoffeePeekIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.feature.discovery.impl.ui.compose.component.DiscoveryMapShopCard
import com.coffeepeek.feature.discovery.domain.model.MapMarker
import com.coffeepeek.feature.discovery.domain.model.MapZone
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import com.coffeepeek.feature.discovery.impl.map.MapAction
import com.coffeepeek.feature.discovery.impl.map.MapState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

@Composable
internal fun MapZoneCard(zone: MapZone, onShowShops: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(CoffeePeekDimens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(Modifier.padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(zone.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(zoneShopCount(zone.shopCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onDismiss) { CoffeePeekIcon(CoffeePeekIcons.Close, stringResource(Res.string.discovery_map_zone_close)) }
            }
            if (zone.description.isNotBlank()) {
                Text(zone.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Button(onShowShops, Modifier.fillMaxWidth().heightIn(min = CoffeePeekDimens.buttonHeight), shape = RoundedCornerShape(percent = 50)) {
                Text(stringResource(Res.string.discovery_map_zone_show_shops))
            }
        }
    }
}

/** Russian and Belarusian pick one/few/many by the last digits; every other language (English) only singles out 1. */
@Composable
private fun zoneShopCount(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val slavic = LocalCoffeePeekLanguageTag.current.let { it.startsWith("ru") || it.startsWith("be") }
    return stringResource(
        when {
            !slavic -> if (count == 1) Res.string.discovery_map_zone_shops_one else Res.string.discovery_map_zone_shops_many
            mod100 in 11..14 -> Res.string.discovery_map_zone_shops_many
            mod10 == 1 -> Res.string.discovery_map_zone_shops_one
            mod10 in 2..4 -> Res.string.discovery_map_zone_shops_few
            else -> Res.string.discovery_map_zone_shops_many
        },
        count,
    )
}

/** Visible shops as cards that swipe around in a loop; swiping selects the shop. */
@Composable
internal fun MapShopCarousel(state: MapState, dismissInput: () -> Unit, onAction: (MapAction) -> Unit, modifier: Modifier = Modifier,
    picksShop: Boolean = false) {
    val selected = state.selectedShop
    val shops = if (selected == null || state.carouselShops.any { it.id == selected.id }) state.carouselShops
        else listOf(selected) + state.carouselShops
    // The pager is rebuilt when the set of shops changes, so it never animates over a list that was swapped under it.
    key(shops.map { it.id }) { MapShopPager(state, shops.distinctBy { it.id }, dismissInput, onAction, modifier, picksShop) }
}

@Composable
private fun MapShopPager(state: MapState, shops: List<MapMarker>, dismissInput: () -> Unit, onAction: (MapAction) -> Unit, modifier: Modifier,
    picksShop: Boolean) {
    if (shops.isEmpty()) return
    val selected = state.selectedShop
    val currentSelectedId by rememberUpdatedState(state.selectedShop?.id)
    val selectedIndex = shops.indexOfFirst { it.id == selected?.id }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = carouselStartPage(shops.size, selectedIndex), pageCount = { if (shops.size > 1) Int.MAX_VALUE else 1 })
    LaunchedEffect(selected?.id, shops.size) {
        if (selected == null || shops.isEmpty()) return@LaunchedEffect
        val current = pager.currentPage % shops.size
        if (current != selectedIndex) {
            val right = (selectedIndex - current + shops.size) % shops.size
            pager.animateScrollToPage(pager.currentPage + if (right <= shops.size / 2) right else right - shops.size)
        }
    }
    LaunchedEffect(pager, shops) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().drop(1).collect { page ->
            val shop = shops.getOrNull(page % shops.size) ?: return@collect
            if (shop.id != currentSelectedId) { dismissInput(); onAction(MapAction.SelectFromCarousel(shop.id)) }
        }
    }
    val position = stringResource(Res.string.discovery_map_carousel_position, pager.currentPage % shops.size + 1, shops.size)
    HorizontalPager(
        pager, modifier.fillMaxWidth().semantics { collectionInfo = CollectionInfo(1, shops.size); stateDescription = position },
        contentPadding = PaddingValues(horizontal = CoffeePeekDimens.spacing4), pageSpacing = CoffeePeekDimens.spacing2, userScrollEnabled = shops.size > 1, beyondViewportPageCount = 1,
    ) { page ->
        val shop = shops[page % shops.size]
        val isSelected = shop.id == selected?.id
        DiscoveryMapShopCard(
            shop, state.cardDetailsOf(shop.id), state.isCardPending(shop.id), state.userLocation?.let { distanceMeters(it, shop.coordinates) },
            onOpen = { if (isSelected) onAction(MapAction.OpenShop(shop.id)) else onAction(MapAction.SelectMarker(shop.id)) },
            onChoose = if (picksShop) ({ onAction(MapAction.OpenShop(shop.id)) }) else null,
        )
    }
}

internal fun carouselStartPage(count: Int, selectedIndex: Int): Int {
    if (count <= 1) return 0
    val middle = Int.MAX_VALUE / 2
    return middle - middle % count + selectedIndex.coerceIn(0, count - 1)
}
