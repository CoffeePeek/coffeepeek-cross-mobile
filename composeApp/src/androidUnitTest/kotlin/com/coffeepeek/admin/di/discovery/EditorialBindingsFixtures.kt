package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.di.collections.FavoriteCollectionsPrompt
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.discovery.api.PublicDiscoveryCatalogs
import com.coffeepeek.feature.discovery.api.PublicCatalogOption
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import com.coffeepeek.feature.favorites.domain.model.FavoriteShop
import com.coffeepeek.feature.favorites.domain.repository.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.koin.dsl.module

/** Resolve production assemblies without opening a screen, account observation or public transport. */
internal fun editorialBindingsFixtures() = module {
    single<EditorialCollectionsRepository> { NoEditorialReads() }
    single<FavoritesRepository> { NoFavoriteReads() }
    single<SessionReader> { NoAccountReads() }
    single<FavoriteCollectionsPrompt> { NoFavoritePrompt() }
    single<PublicDiscoveryCatalogs> { NoCatalogReads() }
}

private class NoEditorialReads : EditorialCollectionsRepository {
    override suspend fun collections(citySlug: String?, locale: String, cursor: String?, limit: Int): Result<EditorialPage<EditorialCollectionSummary>> = error("No public read during DI resolution")
    override suspend fun detail(slug: String, locale: String, limit: Int): Result<EditorialCollectionDetail> = error("No detail during DI resolution")
    override suspend fun items(slug: String, locale: String, cursor: String, limit: Int): Result<EditorialPage<EditorialCollectionPlace>> = error("No paging during DI resolution")
}
private class NoFavoriteReads : FavoritesRepository {
    override fun observe(): Flow<Result<List<FavoriteShop>>> = flow { error("No favorite observation during DI resolution") }
    override suspend fun read(): Result<List<FavoriteShop>> = error("No favorite read")
    override suspend fun save(shop: FavoriteShop): Result<Unit> = error("No favorite write")
    override suspend fun remove(shopId: String): Result<Unit> = error("No favorite write")
    override suspend fun clear(): Result<Unit> = error("No favorite write")
}
private class NoAccountReads : SessionReader {
    override fun peekSession(): Session? = error("No account lease during DI resolution")
    override fun isActiveSession(session: Session?): Boolean = error("No account check during DI resolution")
    override fun observeSession(): Flow<Session?> = flow { error("No account observation during DI resolution") }
    override suspend fun getSession(): Session? = error("No account read during DI resolution")
}
private class NoFavoritePrompt : FavoriteCollectionsPrompt {
    override fun shop(slug: String) = error("No personal action during DI resolution")
    override fun roaster(slug: String) = error("No personal action during DI resolution")
}
private class NoCatalogReads : PublicDiscoveryCatalogs {
    override suspend fun cities(): Result<List<PublicCatalogOption>> = error("No city read during DI resolution")
    override suspend fun brewMethods(): Result<List<PublicCatalogOption>> = error("No brew method read during DI resolution")
}
