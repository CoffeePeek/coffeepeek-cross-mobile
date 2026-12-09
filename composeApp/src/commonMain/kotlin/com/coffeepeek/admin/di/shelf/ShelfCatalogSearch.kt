package com.coffeepeek.admin.di.shelf

import com.coffeepeek.feature.roaster.api.PublicRoasterCatalog
import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.shelf.api.ShelfCoffeePage
import com.coffeepeek.feature.shelf.api.ShelfCoffeeOption
import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch

/** The coffee feature's picker, seen by the shelf only through its own small contract. */
internal class ShelfCatalogSearch(private val picker: CoffeePicker, private val catalog: PublicRoasterCatalog? = null) : ShelfCoffeeSearch {
    override suspend fun search(query: String): Result<List<ShelfCoffeeOption>> =
        picker.search(query).map { items -> items.map { ShelfCoffeeOption(it.slug, it.name, it.roasterName) } }
    override suspend fun searchPage(query: String, page: Int): Result<ShelfCoffeePage> =
        picker.searchPage(query, page).map { response -> ShelfCoffeePage(
            response.items.map { ShelfCoffeeOption(it.slug, it.name, it.roasterName) }, response.hasMore,
        ) }

    override suspend fun filteredPage(query: String, page: Int, roasterName: String?): Result<ShelfCoffeePage> {
        if (roasterName == null) return searchPage(query, page)
        val roasters = catalog?.load() ?: return Result.failure(IllegalStateException("Roaster catalogue unavailable"))
        roasters.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
        if (roasters.isFailure) return Result.failure(roasters.exceptionOrNull()!!)
        val slug = roasters.getOrThrow().singleOrNull { it.name.equals(roasterName, true) }?.slug
            ?: return Result.failure(IllegalStateException("Roaster is not uniquely identified"))
        return picker.searchPage(query, page, slug).map { response -> ShelfCoffeePage(
            response.items.map { ShelfCoffeeOption(it.slug, it.name, it.roasterName) }, response.hasMore,
        ) }
    }

    override suspend fun roasters(query: String): Result<List<String>> =
        catalog?.load()?.map { items -> items.filter { it.name.contains(query.trim(), ignoreCase = true) }
            .map { it.name }.distinct().sorted() } ?: Result.success(emptyList())
}
