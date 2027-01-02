package com.coffeepeek.feature.shop.domain.model

/** Another place of the same city with much in common; the server chooses and orders them. */
data class SimilarShop(
    val slug: String,
    val title: String,
    val address: String? = null,
    val photoUrl: String? = null,
    val rating: Double? = null,
    val reviewCount: Int = 0,
)
