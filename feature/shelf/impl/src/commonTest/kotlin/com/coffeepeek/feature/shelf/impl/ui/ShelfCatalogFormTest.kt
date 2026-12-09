package com.coffeepeek.feature.shelf.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.shelf.api.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfCatalogFormTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() { store.clear(); Dispatchers.resetMain() }
    private fun model(search: ShelfCoffeeSearch) = ShelfAddViewModel(
        FakeShelfRepository(emptyList()), FakeBagScanner(), search, ShelfArrivals(), testCalendar(), searchDelayMillis = 0,
    ).also { store.put("form", it) }

    @Test fun selectedRoasterScopesAllPagesAndClearingRemovesFilter() = runTest {
        val calls = mutableListOf<Triple<String, Int, String?>>()
        val model = model(object : ShelfCoffeeSearch {
            override suspend fun search(query: String) = Result.success(emptyList<ShelfCoffeeOption>())
            override suspend fun filteredPage(query: String, page: Int, roasterName: String?): Result<ShelfCoffeePage> {
                calls += Triple(query, page, roasterName)
                return Result.success(ShelfCoffeePage(listOf(ShelfCoffeeOption("$page", "Bean", roasterName ?: "Other")), page == 1))
            }
        })
        model.onAction(ShelfAddAction.RoasterChosen("River Roasters"))
        runCurrent()
        model.onAction(ShelfAddAction.MoreCoffees)
        runCurrent()
        assertEquals(listOf<Triple<String, Int, String?>>(Triple("", 1, "River Roasters"), Triple("", 2, "River Roasters")), calls)
        model.onAction(ShelfAddAction.RoasterChanged(""))
        runCurrent()
        assertNull(model.state.value.selectedRoaster)
        assertTrue(model.state.value.options.isEmpty())
        model.onAction(ShelfAddAction.QueryChanged("Bean"))
        runCurrent()
        assertEquals(Triple("Bean", 1, null), calls.last())
    }

    @Test fun coffeeResultsAreNotTruncatedAndMorePagesAppendWithoutDuplicates() = runTest {
        val all = (1..12).map { ShelfCoffeeOption("$it", "Coffee $it", "Roast") }
        val pages = mutableListOf<Int>()
        val model = model(object : ShelfCoffeeSearch {
            override suspend fun search(query: String) = Result.success(all)
            override suspend fun searchPage(query: String, page: Int): Result<ShelfCoffeePage> {
                pages += page
                return Result.success(if (page == 1) ShelfCoffeePage(all, true)
                    else ShelfCoffeePage(listOf(all.last(), ShelfCoffeeOption("13", "Coffee 13", "Roast")), false))
            }
        })
        model.onAction(ShelfAddAction.QueryChanged("Coffee"))
        runCurrent()
        assertEquals(12, model.state.value.options.size)
        model.onAction(ShelfAddAction.MoreCoffees)
        model.onAction(ShelfAddAction.MoreCoffees)
        runCurrent()
        assertEquals(listOf(1, 2), pages)
        assertEquals(13, model.state.value.options.size)
        assertFalse(model.state.value.moreCoffees)
    }

    @Test fun roasterSuggestionsAreShownAndSelectionClosesTheList() = runTest {
        val model = model(object : ShelfCoffeeSearch {
            override suspend fun search(query: String) = Result.success(emptyList<ShelfCoffeeOption>())
            override suspend fun roasters(query: String) = Result.success(listOf("River Roasters"))
        })
        model.onAction(ShelfAddAction.RoasterChanged("Ri"))
        runCurrent()
        assertEquals(listOf("River Roasters"), model.state.value.roasterOptions)
        model.onAction(ShelfAddAction.RoasterChosen("River Roasters"))
        runCurrent()
        assertEquals("River Roasters", model.state.value.form.roaster)
        assertTrue(model.state.value.roasterOptions.isEmpty())
        assertFalse(model.state.value.roasterSearching)
    }
}
