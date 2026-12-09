package com.coffeepeek.admin.di.shelf

import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.coffee.api.CoffeePickerItem
import com.coffeepeek.feature.coffee.api.CoffeePickerPage
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalog
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalogEntry
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ShelfCatalogSearchTest {
    private class Picker : CoffeePicker {
        val calls = mutableListOf<Triple<String, Int, String?>>()
        override suspend fun search(query: String) = Result.success(emptyList<CoffeePickerItem>())
        override suspend fun searchPage(query: String, page: Int, roasterSlug: String?): Result<CoffeePickerPage> {
            calls += Triple(query, page, roasterSlug)
            return Result.success(CoffeePickerPage(listOf(CoffeePickerItem("bean", "Bean", "River")), true))
        }
    }

    @Test fun resolvesSelectedNameToPublicSlugForEveryPage() = runTest {
        val picker = Picker()
        val catalog = PublicRoasterCatalog { Result.success(listOf(PublicRoasterCatalogEntry("river", "River", null))) }
        val search = ShelfCatalogSearch(picker, catalog)
        assertTrue(search.filteredPage("", 1, "River").getOrThrow().hasMore)
        search.filteredPage("Bean", 2, "River").getOrThrow()
        assertEquals(listOf<Triple<String, Int, String?>>(Triple("", 1, "river"), Triple("Bean", 2, "river")), picker.calls)
    }

    @Test fun missingOrAmbiguousRoasterCannotFallBackToUnfilteredResults() = runTest {
        val picker = Picker()
        assertTrue(ShelfCatalogSearch(picker).filteredPage("", 1, "River").isFailure)
        val catalog = PublicRoasterCatalog { Result.success(listOf(
            PublicRoasterCatalogEntry("a", "River", null), PublicRoasterCatalogEntry("b", "River", null),
        )) }
        assertTrue(ShelfCatalogSearch(picker, catalog).filteredPage("", 1, "River").isFailure)
        assertTrue(picker.calls.isEmpty())
    }
}
