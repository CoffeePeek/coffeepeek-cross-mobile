package com.coffeepeek.feature.ownership.domain.repository

import com.coffeepeek.feature.ownership.domain.model.*

interface OwnerShelfRepository {
    suspend fun read(shopId: String): Result<ShopShelf>
    suspend fun replace(shopId: String, shelf: ShopShelf): Result<ShopShelf>
    suspend fun search(query: String, page: Int): Result<PackPage>
}
