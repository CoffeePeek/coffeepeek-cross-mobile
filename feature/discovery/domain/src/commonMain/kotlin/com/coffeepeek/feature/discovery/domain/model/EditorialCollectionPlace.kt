package com.coffeepeek.feature.discovery.domain.model

/** Current shop card data plus the editor's note. Unknown opening status remains unknown. */
data class EditorialCollectionPlace(
    val shop: ShopSummary,
    val cityName: String? = null,
    val note: String? = null,
    val isOpen: Boolean? = null,
)
