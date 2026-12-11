package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.api.DiscoveryAccount
import com.coffeepeek.feature.discovery.api.DiscoveryFavorites
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.withContext

/** Deliberately violates cooperative cancellation to exercise the feature's late-owner guard. */
@OptIn(InternalCoroutinesApi::class)
internal class DelayedEditorialFavorites(private val account: DiscoveryAccount) : DiscoveryFavorites {
    val oldIds = CompletableDeferred<Set<String>>()
    override val ids: Flow<Set<String>> = object : Flow<Set<String>> {
        override suspend fun collect(collector: FlowCollector<Set<String>>) {
            if (account.currentAccountKey() == "one") {
                withContext(NonCancellable) { collector.emit(oldIds.await()) }
            } else collector.emit(setOf("new"))
        }
    }
    override suspend fun favoriteIds(): Set<String> = emptySet()
    override suspend fun setFavorite(shop: ShopSummary, favorite: Boolean): Result<Unit> = Result.success(Unit)
}
