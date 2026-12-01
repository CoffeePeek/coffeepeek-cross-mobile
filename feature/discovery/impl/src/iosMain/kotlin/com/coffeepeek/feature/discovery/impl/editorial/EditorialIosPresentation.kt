package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.impl.ui.DiscoveryIosShop

/** Localized rendering values. The shared session remains the sole owner of editorial state. */
data class EditorialIosPresentation(
    val detailMode: Boolean = false, val active: Boolean = false, val citySlug: String? = null,
    val onlyGlobal: Boolean = false, val collections: List<EditorialIosCollection> = emptyList(),
    val detail: EditorialIosCollection? = null, val places: List<EditorialIosPlace> = emptyList(),
    val cities: List<EditorialIosCity> = emptyList(), val loading: Boolean = true,
    val refreshing: Boolean = false, val loadingMore: Boolean = false, val canLoadMore: Boolean = false,
    val failed: Boolean = false, val loadMoreFailed: Boolean = false, val unavailable: Boolean = false,
    val favoriteFailure: Boolean = false, val labels: Map<String, String> = emptyMap(),
)
data class EditorialIosCollection(val slug: String, val title: String, val description: String?,
    val coverUrl: String?, val count: String, val geography: String, val accessibility: String)
data class EditorialIosPlace(val shop: DiscoveryIosShop, val cityName: String?, val note: String?, val openKnown: Boolean)
data class EditorialIosCity(val slug: String, val title: String)
