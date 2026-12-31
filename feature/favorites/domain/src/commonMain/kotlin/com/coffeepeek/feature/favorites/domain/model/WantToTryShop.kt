package com.coffeepeek.feature.favorites.domain.model

/** One coffee shop the account plans to visit. */
data class WantToTryShop(val slug: String, val name: String = "", val photoUrl: String? = null)
