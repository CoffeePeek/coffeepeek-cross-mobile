package com.coffeepeek.feature.ownership.domain.model

data class ShopPack(val slug: String, val name: String, val weight: Int, val available: Boolean) {
    val key get() = "$slug:$weight"
    init { require(slug.isNotBlank() && weight > 0) }
}

data class ShopShelf(val revision: Long, val items: List<ShopPack>) {
    init {
        require(revision >= 0 && items.size <= LIMIT)
        require(items.distinctBy { it.key }.size == items.size)
    }
    companion object { const val LIMIT = 100 }
}

data class PackPage(val items: List<ShopPack>, val hasNext: Boolean)
