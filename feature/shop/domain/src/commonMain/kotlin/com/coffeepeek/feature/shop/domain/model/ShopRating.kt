package com.coffeepeek.feature.shop.domain.model

data class ShopRating(
    val place: Int,
    val service: Int,
    val coffee: Int,
) {
    val average: Double get() = (place + service + coffee) / 3.0
}

data class ShopHelpfulVote(
    val isHelpful: Boolean,
    val helpfulCount: Int,
)
