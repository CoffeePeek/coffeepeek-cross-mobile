package com.coffeepeek.admin.di.discovery

import com.coffeepeek.feature.discovery.impl.editorial.EditorialIosCollection
import com.coffeepeek.feature.discovery.impl.editorial.EditorialIosPresentation

/** Objective-C rendering bridge only; feature implementation types do not escape the framework. */
data class IosEditorialCollectionsState(
    val detailMode: Boolean, val active: Boolean, val citySlug: String?, val onlyGlobal: Boolean,
    val collections: List<IosEditorialCollection>, val detail: IosEditorialCollection?,
    val places: List<IosEditorialPlace>, val cities: List<IosEditorialCity>,
    val loading: Boolean, val refreshing: Boolean, val loadingMore: Boolean, val canLoadMore: Boolean,
    val failed: Boolean, val loadMoreFailed: Boolean, val unavailable: Boolean, val favoriteFailure: Boolean,
    val labels: Map<String, String>,
)
data class IosEditorialCollection(val slug: String, val title: String, val descriptionText: String?,
    val coverUrl: String?, val count: String, val geography: String, val accessibility: String)
data class IosEditorialPlace(val shop: IosDiscoveryShop, val cityName: String?, val note: String?, val openKnown: Boolean)
data class IosEditorialCity(val slug: String, val title: String)

internal fun EditorialIosPresentation.toNative() = IosEditorialCollectionsState(
    detailMode, active, citySlug, onlyGlobal, collections.map { it.toNative() }, detail?.toNative(),
    places.map { IosEditorialPlace(it.shop.toNative(), it.cityName, it.note, it.openKnown) },
    cities.map { IosEditorialCity(it.slug, it.title) }, loading, refreshing, loadingMore, canLoadMore,
    failed, loadMoreFailed, unavailable, favoriteFailure, labels,
)
private fun EditorialIosCollection.toNative() = IosEditorialCollection(slug, title, description, coverUrl, count, geography, accessibility)
