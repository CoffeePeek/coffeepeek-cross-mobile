package com.coffeepeek.feature.coffee.impl

import com.coffeepeek.feature.coffee.api.CoffeePickerItem
import com.coffeepeek.feature.coffee.domain.model.CoffeeFilters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.*

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CoffeePickerApiImplTest {
    @Test fun packChoicesDeduplicateSellerVariantsAndIncludeOutOfStock() = runTest {
        val offers = listOf(500, 250, null, 0, -1, 250, 100_001).map {
            com.coffeepeek.feature.coffee.domain.model.CoffeeOffer(null, null, it,
                availability = com.coffeepeek.feature.coffee.domain.model.CoffeeAvailability.OutOfStock)
        }
        val repository = TestCoffeeRepository().apply {
            search = { Result.success(page().copy(items = listOf(coffee(offers = offers)))) }
        }
        val result = createCoffeePicker(repository).searchPage("", 1).getOrThrow()
        assertFalse(repository.searches.single().filters.availableOnly)
        assertEquals(listOf(250, 500), result.items.single().weightsGrams)
    }

    @Test fun selectedRoasterScopesEmptyQueryAndPagination() = runTest {
        val repository = TestCoffeeRepository().apply { search = { Result.success(page("bean")) } }
        createCoffeePicker(repository).searchPage("", 2, "river-roasters").getOrThrow()
        assertEquals(listOf(SearchCall("", CoffeeFilters(roasters = setOf("river-roasters")), 2)), repository.searches)
    }

    @Test fun pickerUsesTrimmedQueryFirstPageAndNoFilters() = runTest {
        val repository = TestCoffeeRepository().apply { search = { Result.success(page("one", "two")) } }
        val picker = createCoffeePicker(repository)
        val result = picker.search(" Roast ").getOrThrow()
        assertEquals(listOf(SearchCall("Roast", CoffeeFilters(), 1)), repository.searches)
        assertEquals(listOf(CoffeePickerItem("one", "Coffee one", "Roast"), CoffeePickerItem("two", "Coffee two", "Roast")), result)
    }

    @Test fun pagedPickerPassesPageAndExposesRemainingResults() = runTest {
        val repository = TestCoffeeRepository().apply { search = { Result.success(page("second").copy(currentPage = 2, totalPages = 3)) } }
        val result = createCoffeePicker(repository).searchPage(" Roast ", 2).getOrThrow()
        assertEquals(2, repository.searches.single().page)
        assertTrue(result.hasMore)
        assertEquals("second", result.items.single().slug)
    }

    @Test fun requestFailureIsPreservedWithoutThrowing() = runTest {
        val failure = IllegalStateException("test failure")
        val repository = TestCoffeeRepository().apply { search = { Result.failure(failure) } }
        assertSame(failure, createCoffeePicker(repository).search("").exceptionOrNull())
    }

    @Test fun thrownCancellationEscapesThePublicContract() = runTest {
        val repository = TestCoffeeRepository().apply { search = { throw CancellationException("cancelled") } }
        assertFailsWith<CancellationException> { createCoffeePicker(repository).search("") }
    }

    @Test fun cancellationInResultStillEscapesThePublicContract() = runTest {
        val repository = TestCoffeeRepository().apply { search = { Result.failure(CancellationException("cancelled")) } }
        assertFailsWith<CancellationException> { createCoffeePicker(repository).search("") }
    }

    @Test fun cancelledCallerCannotReceiveLatePickerRows() = runTest {
        val gate = CompletableDeferred<Unit>()
        var delivered = false
        val repository = TestCoffeeRepository().apply { search = {
            withContext(NonCancellable) { gate.await() }; Result.success(page())
        } }
        val job = launch { createCoffeePicker(repository).search(""); delivered = true }
        runCurrent(); job.cancel(); gate.complete(Unit); job.join()
        assertFalse(delivered)
    }
}
