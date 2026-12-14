package com.coffeepeek.feature.ownership.impl

import com.coffeepeek.feature.ownership.domain.model.ShopPack
import com.coffeepeek.feature.ownership.impl.ui.compose.model.OwnerShelfState

class OwnershipNativeShelf internal constructor(state: OwnerShelfState) {
    val shopId = state.shopId
    val title = state.title
    val loading = state.loading
    val busy = state.busy
    val loaded = state.loaded
    val dirty = state.dirty
    val saved = state.saved
    val searching = state.searching
    val hasNext = state.hasNext
    val searched = state.searched
    val problem = state.problem?.name
    val searchFailed = state.searchFailed
    val items = state.items.map(::OwnershipNativePack)
    val results = state.results.map(::OwnershipNativePack)
    val query = state.query
}

class OwnershipNativePack internal constructor(pack: ShopPack) {
    val slug = pack.slug
    val name = pack.name
    val weight = pack.weight
    val available = pack.available
    val key = pack.key
}
