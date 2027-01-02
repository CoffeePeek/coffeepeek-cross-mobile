package com.coffeepeek.admin.di.favorites


import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.favorites.data.repository.createAccountFavorites
import com.coffeepeek.feature.favorites.data.repository.createWantToTryList
import com.coffeepeek.feature.favorites.domain.repository.AccountFavorites
import com.coffeepeek.feature.favorites.domain.repository.FavoriteRoastersRepository
import com.coffeepeek.feature.favorites.domain.repository.FavoritesAccount
import com.coffeepeek.feature.favorites.domain.repository.WantToTryList
import com.coffeepeek.feature.favorites.domain.usecase.ObserveFavoriteIdsUseCase
import com.coffeepeek.feature.roaster.api.PublicRoasterDetails
import org.koin.dsl.module

/** Both platforms adapt the existing server source; local storage is never registered here. */
internal fun serverFavoritesModule() = module {
    single<AccountFavorites> { createAccountFavorites(get<ApiClients>().client, get()) }
    single<WantToTryList> { createWantToTryList(get<ApiClients>().client, get()) }
    includes(serverFavoriteShopsModule())
    single<FavoritesAccount> { SessionFavoritesAccount(get()) }
    factory { ObserveFavoriteIdsUseCase(get()) }
    single<FavoriteRoastersRepository> {
        val roasters = get<PublicRoasterDetails>()
        AccountFavoriteRoasters(get(), get()) { slug -> roasters.load(slug).map { it.photoUrl } }
    }
}
