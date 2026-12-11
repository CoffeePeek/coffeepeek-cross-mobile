package com.coffeepeek.feature.discovery.domain.model

data class EditorialCollectionDetail(
    val summary: EditorialCollectionSummary,
    val items: List<EditorialCollectionPlace>,
    val nextCursor: String? = null,
)
