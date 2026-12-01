package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.feature.discovery.api.EditorialCollectionsAnalytics

/** Uses the existing consent/session service. Collection references are public, bounded slugs. */
internal class AppEditorialCollectionsAnalytics : EditorialCollectionsAnalytics {
    override fun collectionOpened(slug: String, revision: String, placement: String, position: Int) {
        Analytics.track(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, "collection_slug" to slug,
            "published_revision" to revision, "placement" to placement, "position" to position)
    }
    override fun catalogOpened(citySlug: String?) {
        val properties = citySlug?.let { mapOf("city_slug" to it) }.orEmpty()
        Analytics.service?.track(AnalyticsEvent.EDITORIAL_CATALOG_OPENED, properties)
    }
    override fun shopOpened(collectionSlug: String, revision: String, shopSlug: String, position: Int) {
        Analytics.track(AnalyticsEvent.EDITORIAL_COLLECTION_SHOP_OPENED, "collection_slug" to collectionSlug,
            "published_revision" to revision, "shop_slug" to shopSlug, "position" to position)
    }
    override fun shared(collectionSlug: String, revision: String) {
        Analytics.track(AnalyticsEvent.EDITORIAL_COLLECTION_SHARED, "collection_slug" to collectionSlug, "published_revision" to revision)
    }
}
