package com.coffeepeek.feature.discovery.impl.ui

import com.coffeepeek.feature.discovery.api.*
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import com.coffeepeek.feature.discovery.domain.rules.searchText
import com.coffeepeek.feature.discovery.domain.rules.visibleShops
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.map.canvasClusters
import com.coffeepeek.feature.discovery.impl.search.*
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.ui.compose.component.intervalLabel

internal suspend fun DiscoveryIosResources.discoveryIosState(snapshot: NativeDiscoverySnapshot, picker: Boolean): DiscoveryIosState {
    val search = snapshot.search
    val sections = search.nativeSections(picker)
    val resolved = ResolvedDiscoveryIosContent(
        sections.shops.map { iosShop(it, search) },
        sections.recent.map { iosShop(it, search) }, iosMapRows(snapshot.map, search),
        snapshot.map.suggestions.map { iosShop(it, search) }, if (picker) emptyList() else iosChips(search), discoveryIosLabels(picker),
        iosLocationNotice(search, snapshot.map, snapshot.overlay.mapExpanded))
    return snapshot.iosState(picker, resolved, search.checkInShopPickerResults(), sections)
}

private data class ResolvedDiscoveryIosContent(val shops: List<DiscoveryIosShop>, val recents: List<DiscoveryIosShop>,
    val mapShops: List<DiscoveryIosShop>, val suggestions: List<DiscoveryIosShop>, val chips: List<DiscoveryIosChip>,
    val labels: Map<String, String>, val locationNotice: String?)

internal fun nativeDiscoveryLoadingState(picker: Boolean): DiscoveryIosState {
    val empty = NativeDiscoverySnapshot(SearchState(), MapState(), NativeDiscoveryOverlay(), false)
    return empty.iosState(picker, ResolvedDiscoveryIosContent(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyMap(), null),
        CheckInShopPickerResults(null, false, true), CheckInShopPickerSections(emptyList(), emptyList(), null, false))
}

private fun NativeDiscoverySnapshot.iosState(picker: Boolean, resolved: ResolvedDiscoveryIosContent,
    pickerResults: CheckInShopPickerResults, sections: CheckInShopPickerSections): DiscoveryIosState = DiscoveryIosState(
        picker, overlay.active && !search.showFilters, search.query, search.showsDiscovery, overlay.mapExpanded, overlay.roastersExpanded,
        !picker && search.query.isNotBlank() && overlay.hasRoasters != false,
        !picker && search.iosCanSuggestRoaster(overlay.hasRoasters), overlay.scrollRevision, overlay.bottomClearance,
        search.isLoading || (picker && (pickerResults.pending || search.isRefreshing)), search.isRefreshing, search.isLoadingMore,
        search.canLoadMore && (!picker || search.pickerResultCriteria?.matchesPickerQuery(search.criteria) == true),
        search.error != null, search.loadMoreError != null, !picker && search.canSuggestShop,
        search.emptyReason?.name, resolved.locationNotice,
        search.locationSettingsNeeded || (overlay.mapExpanded && map.locationSettingsNeeded), search.favoriteFailureId != null,
        overlay.canContinue && !overlay.mapExpanded && !overlay.roastersExpanded,
        resolved.shops, resolved.recents, resolved.mapShops, map.selectedShop?.id,
        resolved.suggestions, map.showSuggestions, map.searchFailed, map.isSearchLoading,
        map.selectedZone?.let { DiscoveryIosZone(it.name, it.description, it.shopCount) },
        map.viewportFailed, map.isTruncated, resolved.chips, search.activeFilterCount, resolved.labels,
        pickerResults.query, pickerResults.nearby, sections.heading?.labelKey, sections.offersNearest, !picker && search.hasNoSearchMatches(overlay.hasRoasters),
    )

private val CheckInShopPickerHeading.labelKey get() = when (this) {
    CheckInShopPickerHeading.Nearby -> "nearby"
    CheckInShopPickerHeading.Shops -> "shops"
}

internal suspend fun DiscoveryIosResources.iosShop(shop: ShopSummary, state: SearchState): DiscoveryIosShop {
    val distance = shop.distanceMeters ?: state.userLocation?.let { user -> shop.coordinates?.let { distanceMeters(user, it) } }
    return DiscoveryIosShop(shop.id, shop.title, shop.photoUrl, shop.address,
        shop.rating?.takeIf { it > 0 }?.let(::oneDecimal),
        if (shop.checkInCount > 0) text(Res.string.discovery_map_card_checkins, shop.checkInCount) else null,
        distance?.let { this.distance(it) }, text(when (shop.kind) {
            ShopKind.Specialty -> Res.string.discovery_shop_kind_specialty
            ShopKind.CoffeeBar -> Res.string.discovery_shop_kind_coffee_bar
            ShopKind.Cafe -> Res.string.discovery_shop_kind_cafe
        }), shop.tags, shop.isFavorite, shop.id in state.favoriteUpdates,
        text(if (shop.isFavorite) Res.string.discovery_favorite_remove else Res.string.discovery_favorite_add),
        shop.isOpen, shop.isNew, null, DiscoveryIosShopDecoration(shop.coffeeWave?.let { waveLabel(it) },
            shop.checkInCount, shop.brewMethods.map { DiscoveryIosBrewMethod(it, brew(it)) }, shop.roasterLogos))
}

/** Every map card names each value it lacks, so all cards fill the same rows. */
private suspend fun DiscoveryIosResources.iosMapRows(map: MapState, search: SearchState): List<DiscoveryIosShop> = iosMapShops(map).map {
    val details = map.cardDetailsOf(it.id)
    val row = iosShop(it, search)
    row.copy(detail = if (details == null) "—" else row.detail ?: text(Res.string.discovery_map_card_no_checkins),
        hours = iosMapHours(details), detailsPending = map.isCardPending(it.id),
        photoUrls = details?.photoUrls.orEmpty())
}

private suspend fun DiscoveryIosResources.iosMapHours(details: MapShopDetails?): String {
    if (details == null) return text(Res.string.discovery_map_card_unavailable)
    if (details.hours?.isClosed == true) return text(Res.string.discovery_map_card_closed)
    val interval = details.hours?.intervalLabel() ?: return text(Res.string.discovery_map_card_hours_missing)
    return text(Res.string.discovery_map_card_hours,
        text(if (details.isOpen) Res.string.discovery_map_card_open else Res.string.discovery_map_card_closed), interval)
}

private fun iosMapShops(state: MapState): List<ShopSummary> {
    val markers = (state.carouselShops + listOfNotNull(state.selectedShop).filterNot { selected -> state.carouselShops.any { it.id == selected.id } }).distinctBy { it.id }
    return markers.map { marker ->
        val details = state.cardDetailsOf(marker.id)
        ShopSummary(marker.id, marker.title, details?.rating, details?.reviewCount ?: 0,
            photoUrl = details?.photoUrl, isOpen = details?.isOpen == true && details.hours?.intervalLabel() != null, kind = marker.kind, coordinates = marker.coordinates, coffeeWave = details?.coffeeWave ?: marker.coffeeWave)
    }
}

private suspend fun DiscoveryIosResources.iosLocationNotice(search: SearchState, map: MapState, expanded: Boolean): String? = when {
    search.nearbyRequested -> text(Res.string.discovery_location_pending)
    search.locationUnavailable || search.locationSettingsNeeded || (expanded && map.locationSettingsNeeded) ->
        text(Res.string.discovery_location_unavailable)
    else -> null
}

private suspend fun DiscoveryIosResources.iosChips(state: SearchState): List<DiscoveryIosChip> = with(state.filters) {
    listOf(
        DiscoveryIosChip("nearby", text(Res.string.discovery_quick_nearby), nearbyOnly),
        DiscoveryIosChip("open-only", text(Res.string.discovery_quick_open), openOnly),
        DiscoveryIosChip("new", text(Res.string.discovery_quick_new), newOnly),
        DiscoveryIosChip("visited", text(Res.string.discovery_quick_visited), visitedOnly),
        DiscoveryIosChip("favorites", text(Res.string.discovery_quick_favorites), favoritesOnly),
        DiscoveryIosChip(ShopKind.Specialty.name, text(Res.string.discovery_kind_specialty), kind == ShopKind.Specialty),
        DiscoveryIosChip(ShopKind.CoffeeBar.name, text(Res.string.discovery_kind_coffee_bar), kind == ShopKind.CoffeeBar),
        DiscoveryIosChip(ShopKind.Cafe.name, text(Res.string.discovery_kind_cafe), kind == ShopKind.Cafe),
    )
}
