package com.coffeepeek.feature.shop.domain.repository

import com.coffeepeek.feature.shop.domain.model.ShopDetails
import kotlinx.coroutines.flow.Flow

/** The account's private "want to try" list, separate from favorites; application composition supplies the adapter. */
interface ShopWantToTry {
    fun observeIds(): Flow<Result<Set<String>>>
    suspend fun set(shop: ShopDetails, wanted: Boolean): Result<Unit>
}
