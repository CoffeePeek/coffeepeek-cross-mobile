package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionScope
import com.coffeepeek.feature.discovery.impl.resources.*
import com.coffeepeek.feature.discovery.impl.search.SearchState
import com.coffeepeek.feature.discovery.impl.ui.*

internal suspend fun DiscoveryIosResources.editorialIosState(state: EditorialState): EditorialIosPresentation {
    val labels = discoveryIosLabels(false) + editorialIosLabels()
    return EditorialIosPresentation(state.placement == EditorialPlacement.Detail, state.active, state.citySlug,
        state.onlyGlobal, state.collections.map { editorialCollection(it) }, state.detail?.summary?.let { editorialCollection(it) },
        state.places.map { EditorialIosPlace(iosShop(it.shop, SearchState(favoriteUpdates = state.favoritePending)),
            it.cityName, it.note, it.isOpen != null) }, state.cities.map { EditorialIosCity(it.id, it.name) },
        state.isLoading, state.isRefreshing, state.loadingMore, state.nextCursor != null, state.failed,
        state.loadMoreFailed, state.unavailable, state.favoriteFailure != null, labels)
}

private suspend fun DiscoveryIosResources.editorialCollection(item: EditorialCollectionSummary): EditorialIosCollection {
    val geography = item.cityName.takeIf { item.scope == EditorialCollectionScope.City } ?: text(Res.string.discovery_editorial_global)
    return EditorialIosCollection(item.slug, item.title, item.description, item.coverUrl ?: item.thumbnailUrl,
        text(Res.string.discovery_editorial_count, item.visibleShopCount), geography,
        text(Res.string.discovery_editorial_card_description, item.title, item.visibleShopCount, geography))
}

private suspend fun DiscoveryIosResources.editorialIosLabels(): Map<String, String> = editorialLabels().mapValues { text(it.value) }
private fun editorialLabels() = mapOf(
    "editorial-title" to Res.string.discovery_editorial_title, "all" to Res.string.discovery_editorial_all,
    "global" to Res.string.discovery_editorial_global, "only-global" to Res.string.discovery_editorial_only_global,
    "from" to Res.string.discovery_editorial_from, "share" to Res.string.discovery_editorial_share,
    "back" to Res.string.discovery_editorial_back, "editorial-loading" to Res.string.discovery_editorial_loading,
    "editorial-error" to Res.string.discovery_editorial_error, "unavailable" to Res.string.discovery_editorial_unavailable,
    "unavailable-message" to Res.string.discovery_editorial_unavailable_message,
    "editorial-empty" to Res.string.discovery_editorial_empty, "empty-places" to Res.string.discovery_editorial_empty_places,
    "load-more" to Res.string.discovery_editorial_load_more, "city" to Res.string.discovery_editorial_city,
    "refresh" to Res.string.discovery_editorial_refresh, "favorite-error" to Res.string.discovery_editorial_favorite_error,
)
