package com.coffeepeek.feature.discovery.domain.model

/** A published editorial document; its identity is independent from personal saved collections. */
data class EditorialCollectionSummary(
    val id: String,
    val slug: String,
    val canonicalPath: String,
    val title: String,
    val publishedRevisionId: String,
    val description: String? = null,
    val scope: EditorialCollectionScope = EditorialCollectionScope.Global,
    val cityId: String? = null,
    val cityName: String? = null,
    val coverUrl: String? = null,
    val thumbnailUrl: String? = null,
    val visibleShopCount: Int = 0,
    val publishedAtUtc: String? = null,
)
