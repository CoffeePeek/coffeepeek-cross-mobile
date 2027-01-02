package com.coffeepeek.feature.shop.domain.repository

import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.model.BranchShelf
import com.coffeepeek.feature.shop.domain.model.SimilarShop

interface ShopDetailsRepository {
    suspend fun getCoffeeShelf(slug: String): Result<BranchShelf>
    /** Empty when nothing is similar enough. */
    suspend fun getSimilarShops(slug: String): Result<List<SimilarShop>>
    suspend fun getDetails(shopId: String): Result<ShopDetails>
}
