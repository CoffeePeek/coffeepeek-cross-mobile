package com.coffeepeek.feature.favorites.data.repository

import com.coffeepeek.core.session.SessionStore
import com.coffeepeek.feature.favorites.data.backend.WantToTryBackend
import com.coffeepeek.feature.favorites.domain.model.FavoriteAddress
import com.coffeepeek.feature.favorites.domain.model.FavoriteEntry
import com.coffeepeek.feature.favorites.domain.model.FavoriteKind
import com.coffeepeek.feature.favorites.domain.model.FavoriteTarget
import com.coffeepeek.feature.favorites.domain.model.WantToTryShop
import com.coffeepeek.feature.favorites.domain.repository.WantToTryList
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.map

/** [client] is the authenticated API client. */
fun createWantToTryList(client: HttpClient, sessions: SessionStore): WantToTryList =
    RemoteWantToTryList(RemoteAccountFavorites(WantToTryBackend(client), sessions))

/** The list has the same rows and account rules as favorites, but its own server path and its own memory. */
internal class RemoteWantToTryList(private val entries: RemoteAccountFavorites) : WantToTryList {
    override fun observe() = entries.observeConfirmed().map { result -> result.map { rows -> rows.mapNotNull { it.toShop() } } }

    override fun observeSlugs() = entries.observeMemberships()
        .map { result -> result.map { targets -> targets.mapTo(mutableSetOf()) { it.slug }.toSet() } }

    override suspend fun refresh(): Result<Unit> = entries.getFavorites(refresh = true).map { }

    override suspend fun set(shop: WantToTryShop, wanted: Boolean): Result<Unit> = entries.setFavorite(shop.toEntry(), wanted)

    override fun markVisited(slug: String) = entries.applyConfirmedRemoval(FavoriteTarget(FavoriteKind.CoffeeShop, slug))

    override fun clearCache() = entries.clearCache()
}

private fun FavoriteEntry.toShop() = slug?.let { WantToTryShop(it, name, coverPhotoUrl) }

private fun WantToTryShop.toEntry() = FavoriteEntry(FavoriteKind.CoffeeShop,
    address = FavoriteAddress(slug, "/coffee-shops/$slug", revision = 1, isAlias = false), name = name, coverPhotoUrl = photoUrl)
