package com.coffeepeek.feature.discovery.api

/** Consent and transport stay with the application's existing analytics service. */
interface EditorialCollectionsAnalytics {
    fun collectionOpened(slug: String, revision: String, placement: String, position: Int) = Unit
    fun catalogOpened(citySlug: String?) = Unit
    fun shopOpened(collectionSlug: String, revision: String, shopSlug: String, position: Int) = Unit
    fun shared(collectionSlug: String, revision: String) = Unit
}

object NoEditorialCollectionsAnalytics : EditorialCollectionsAnalytics
