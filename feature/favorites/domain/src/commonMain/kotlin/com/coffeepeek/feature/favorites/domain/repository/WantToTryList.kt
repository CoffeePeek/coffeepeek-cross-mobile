package com.coffeepeek.feature.favorites.domain.repository

import com.coffeepeek.feature.favorites.domain.model.WantToTryShop
import kotlinx.coroutines.flow.Flow

/**
 * The signed-in account's private plan: coffee shops to visit. It is separate from favorites and collections, and the
 * server removes a shop by itself once the account checks in there.
 */
interface WantToTryList {
    /** Newest first; emits only answers the server confirmed, never an empty placeholder while loading. */
    fun observe(): Flow<Result<List<WantToTryShop>>>

    /** Known marks by shop slug; empty until the first answer. */
    fun observeSlugs(): Flow<Result<Set<String>>>
    suspend fun refresh(): Result<Unit>
    suspend fun set(shop: WantToTryShop, wanted: Boolean): Result<Unit>

    /** The server drops a visited shop shortly after its check-in; this shows it at once and sends nothing. */
    fun markVisited(slug: String)

    /** Clears the device's memory only; the server list stays. */
    fun clearCache()
}
