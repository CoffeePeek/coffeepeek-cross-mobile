package com.coffeepeek.feature.loyalty.api

/** null means no published program; transport and contract errors are failures. */
fun interface LoyaltyEntry {
    suspend fun programByShop(slug: String): Result<ShopProgram?>
}

data class ShopProgram(
    val id: String,
    val name: String,
    val paused: Boolean,
    /** No stamp rule at this point when only campaigns include the shop. */
    val stampThreshold: Int?,
    val shopId: String? = null,
)
