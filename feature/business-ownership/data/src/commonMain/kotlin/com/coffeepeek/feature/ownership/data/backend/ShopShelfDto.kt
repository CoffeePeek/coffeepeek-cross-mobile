package com.coffeepeek.feature.ownership.data.backend

import com.coffeepeek.feature.ownership.domain.model.*
import kotlinx.serialization.Serializable

@Serializable
internal data class ShopShelfDto(val revision: Long, val items: List<PackDto>) {
    fun domain() = ShopShelf(revision, items.map { ShopPack(it.coffeeSlug, it.coffeeName, it.weightGrams, it.isAvailable) })
}

@Serializable
internal data class PackDto(val coffeeSlug: String, val coffeeName: String, val weightGrams: Int, val isAvailable: Boolean)

@Serializable
internal data class ReplaceShelf(val items: List<WritePack>)

@Serializable
internal data class WritePack(val coffeeSlug: String, val weightGrams: Int, val isAvailable: Boolean)
