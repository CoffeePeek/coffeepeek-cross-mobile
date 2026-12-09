package com.coffeepeek.feature.coffee.api

/** Narrow public capability for selecting a published catalogue product, not its full domain model. */
interface CoffeePicker {
    suspend fun search(query: String): Result<List<CoffeePickerItem>>
    suspend fun searchPage(query: String, page: Int, roasterSlug: String?): Result<CoffeePickerPage> =
        if (roasterSlug == null) searchPage(query, page)
        else Result.failure(UnsupportedOperationException("Roaster filter unavailable"))
    suspend fun searchPage(query: String, page: Int): Result<CoffeePickerPage> =
        if (page == 1) search(query).map { CoffeePickerPage(it, false) }
        else Result.success(CoffeePickerPage(emptyList(), false))
}

data class CoffeePickerPage(val items: List<CoffeePickerItem>, val hasMore: Boolean)
