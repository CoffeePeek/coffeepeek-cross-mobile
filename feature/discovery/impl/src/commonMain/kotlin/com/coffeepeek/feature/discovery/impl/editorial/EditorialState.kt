package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.domain.model.*

enum class EditorialPlacement { Feed, Catalog, Detail }

data class EditorialState(
    val placement: EditorialPlacement,
    val citySlug: String? = null,
    val locale: String = "ru",
    val active: Boolean = false,
    val onlyGlobal: Boolean = false,
    val collections: List<EditorialCollectionSummary> = emptyList(),
    val detail: EditorialCollectionDetail? = null,
    val nextCursor: String? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val failed: Boolean = false,
    val loadMoreFailed: Boolean = false,
    val unavailable: Boolean = false,
    val favoritePending: Set<String> = emptySet(),
    val favoriteIds: Set<String> = emptySet(),
    val favoriteFailure: String? = null,
    val cities: List<CityEntry> = emptyList(),
) {
    val places: List<EditorialCollectionPlace> get() = detail?.items.orEmpty().map { place ->
        place.copy(shop = place.shop.copy(isFavorite = place.shop.id in favoriteIds))
    }
}
