package com.coffeepeek.feature.shop.domain.repository

import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.model.BranchShelf

interface ShopDetailsRepository {
    suspend fun getCoffeeShelf(slug: String): Result<BranchShelf>
    suspend fun getDetails(shopId: String): Result<ShopDetails>
}
