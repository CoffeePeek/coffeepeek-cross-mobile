package com.coffeepeek.feature.coffee.impl

import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.coffee.api.CoffeePickerItem
import com.coffeepeek.feature.coffee.api.CoffeePickerPage
import com.coffeepeek.feature.coffee.domain.model.CoffeeFilters
import com.coffeepeek.feature.coffee.domain.repository.CoffeeRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Application composition supplies the repository; API callers never see it or its models. */
fun createCoffeePicker(repository: CoffeeRepository): CoffeePicker = CoffeePickerApiImpl(repository)

internal class CoffeePickerApiImpl(private val repository: CoffeeRepository) : CoffeePicker {
    override suspend fun search(query: String): Result<List<CoffeePickerItem>> = searchPage(query, 1).map { it.items }

    override suspend fun searchPage(query: String, page: Int): Result<CoffeePickerPage> = searchPage(query, page, null)

    override suspend fun searchPage(query: String, page: Int, roasterSlug: String?): Result<CoffeePickerPage> {
        require(page > 0)
        require(roasterSlug == null || roasterSlug.isNotBlank() && roasterSlug.length <= 200)
        val filters = CoffeeFilters(roasters = roasterSlug?.let { setOf(it) }.orEmpty())
        val result = repository.search(query.trim(), filters, page)
        currentCoroutineContext().ensureActive()
        result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
        return result.map { response -> CoffeePickerPage(
            response.items.map { coffee ->
                val weights = coffee.offers.mapNotNull { it.weightGrams }.filter { it in 1..100_000 }.distinct().sorted()
                CoffeePickerItem(coffee.slug, coffee.name, coffee.roasterName, weights)
            }, response.currentPage < response.totalPages,
        ) }
    }
}
