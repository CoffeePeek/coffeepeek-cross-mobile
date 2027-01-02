package com.coffeepeek.admin.di.profile

import com.coffeepeek.feature.favorites.domain.model.WantToTryShop
import com.coffeepeek.feature.favorites.domain.repository.WantToTryList
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.api.ProfileWantToTryShop
import kotlinx.coroutines.flow.map

internal fun profileWantToTry(list: WantToTryList): ProfileWantToTryPort = object : ProfileWantToTryPort {
    override fun observe() = list.observe().map { result ->
        result.map { shops -> shops.map { ProfileWantToTryShop(it.slug, it.name, it.photoUrl) } }
    }
    override suspend fun refresh() = list.refresh()
    override suspend fun remove(shop: ProfileWantToTryShop) =
        list.set(WantToTryShop(shop.slug, shop.name, shop.photoUrl), wanted = false)
}
