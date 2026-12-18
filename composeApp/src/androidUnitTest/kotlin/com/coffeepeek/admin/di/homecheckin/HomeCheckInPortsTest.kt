package com.coffeepeek.admin.di.homecheckin

import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.shop.CheckInTestSessions
import com.coffeepeek.admin.di.catalog.BrewMethodCatalog
import com.coffeepeek.admin.di.catalog.BrewMethodOption
import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.coffee.api.CoffeePickerItem
import com.coffeepeek.admin.utils.PickedImage
import com.coffeepeek.core.session.Session
import com.coffeepeek.feature.homecheckin.domain.model.*
import com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationRepository
import com.coffeepeek.feature.shop.domain.model.ShopConsumedDrinkOption
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class HomeCheckInPortsTest {
    @Test fun catalogMapsActualSlugsLabelsAndHistoricalAliasesWithoutASecondBackend() = runTest {
        val lease = CheckInHistorySession(CheckInTestSessions())
        val queries = mutableListOf<String>()
        val catalog = AppHomeCheckInCatalog(lease, object : CoffeePicker {
            override suspend fun search(query: String): Result<List<CoffeePickerItem>> {
                queries += query; return Result.success(listOf(CoffeePickerItem("slug", "Зерно", "Обжарщик")))
            }
        }, BrewMethodCatalog { Result.success(listOf(BrewMethodOption("hario-v60", "Hario V60"))) },
            { Result.success(listOf(ShopConsumedDrinkOption("espresso", "Эспрессо", "Espresso"))) })
        assertEquals("slug", catalog.searchBeans("query").getOrThrow().single().slug)
        assertEquals(listOf("query"), queries)
        val method = catalog.brewMethods().getOrThrow().single()
        assertEquals("hario-v60", method.code); assertEquals("Hario V60", method.name)
        assertEquals(setOf("pour_over"), method.previousCodes)
        val drink = catalog.drinkOptions().getOrThrow().single()
        assertEquals("espresso", drink.slug)
        assertEquals("Эспрессо", drink.nameRu)
    }

    @Test fun repositoryKeepsResultsAndTokenRenewalButRevokedLeaseNeverStartsAnotherCall() = runTest {
        val sessions = CheckInTestSessions()
        val lease = CheckInHistorySession(sessions)
        val source = Repository()
        val repository = AppHomeCheckInRepository(lease, source)
        sessions.applySession(Session("renewed", userId = "owner"))
        assertTrue(repository.delete("id").isSuccess)
        val failure = repository.detail("id").exceptionOrNull()
        assertSame(source.failure, failure)
        assertTrue(repository.page(1, 10, null).isSuccess)
        assertTrue(repository.calendar(HomePreparationDateRange("2026-10-01", "2026-10-17")).isSuccess)
        assertSame(source.failure, repository.create(HomePreparationInput("2026-10-17T07:00:00Z")).exceptionOrNull())
        assertSame(source.failure, repository.update("id", HomePreparationInput("2026-10-17T07:00:00Z")).exceptionOrNull())
        assertEquals(6, source.calls)
        sessions.applySession(null)
        assertFailsWith<CancellationException> { repository.delete("id") }
        assertEquals(6, source.calls)
    }

    @Test fun guestCatalogueDoesNotInvokeActualPortsAndPickedOriginalsAreBounded() = runTest {
        val lease = CheckInHistorySession(CheckInTestSessions(null))
        val catalog = AppHomeCheckInCatalog(lease, object : CoffeePicker {
            override suspend fun search(query: String): Result<List<CoffeePickerItem>> = error("Guest search")
        }, BrewMethodCatalog { error("Guest methods") }, { error("Guest drinks") })
        assertTrue(catalog.brewMethods().isFailure); assertTrue(catalog.searchBeans("").isFailure)
        assertTrue(catalog.drinkOptions().isFailure)
        val bytes = byteArrayOf(2)
        val photos = (1..7).map { PickedImage(bytes, it.toString()) }
        val selected = photos.toHomePreparationPhotos(99)
        assertEquals(5, selected.size)
        assertEquals(2, photos.toHomePreparationPhotos(2).size)
        assertTrue(photos.toHomePreparationPhotos(-1).isEmpty())
        bytes[0] = 0
        assertContentEquals(byteArrayOf(2), selected.first().bytes)
    }

    @Test fun dateAssemblyPreservesCivilDateAndLimitsInitialTimestampPrecision() {
        val dates = appHomeCheckInDates()
        val instant = dates.currentInstant()
        assertTrue(Regex("""\.\d{1,3}Z$|:\d{2}Z$""").containsMatchIn(instant))
        assertEquals("2026-10-16", dates.localDate(dates.civilDateToInstant("2026-10-16")))
        val previous = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ru"))
        try { assertEquals("16 октября 2026", dates.formatDate("2026-10-16")) } finally { java.util.Locale.setDefault(previous) }
        assertEquals("Pour over", dates.formatMethod("pour_over"))
    }

    @Test fun anUnreadableServerDateDoesNotBreakTheForm() {
        val dates = appHomeCheckInDates()
        assertEquals("not-a-date", dates.formatDate("not-a-date"))
        assertEquals("", dates.formatDate(""))
        assertEquals("2026-02-30", dates.formatDate("2026-02-30"))
        assertTrue(dates.civilDateToInstant("2026-13-01").endsWith("Z"))
    }

    @Test fun catalogueTransportMessagesStayHiddenAndReturnedCancellationIsRethrown() = runTest {
        val lease = CheckInHistorySession(CheckInTestSessions())
        val catalog = AppHomeCheckInCatalog(lease, object : CoffeePicker {
            override suspend fun search(query: String): Result<List<CoffeePickerItem>> =
                Result.failure(java.io.IOException("Private transport details"))
        }, BrewMethodCatalog { Result.failure(CancellationException("cancelled")) }, { Result.success(emptyList()) })
        val failure = catalog.searchBeans("").exceptionOrNull() as HomePreparationFailure
        assertEquals(HomePreparationIssue.Offline, failure.issue)
        assertFalse(failure.message.orEmpty().contains("Private transport details"))
        assertFailsWith<CancellationException> { catalog.brewMethods() }
    }

    private class Repository : HomePreparationRepository {
        val failure = HomePreparationFailure(HomePreparationIssue.NotFound)
        var calls = 0
        override suspend fun detail(id: String): Result<HomePreparation> { calls++; return Result.failure(failure) }
        override suspend fun create(input: HomePreparationInput): Result<HomePreparation> { calls++; return Result.failure(failure) }
        override suspend fun update(id: String, input: HomePreparationInput): Result<HomePreparation> { calls++; return Result.failure(failure) }
        override suspend fun delete(id: String): Result<Unit> { calls++; return Result.success(Unit) }
        override suspend fun page(page: Int, pageSize: Int, range: HomePreparationDateRange?): Result<HomePreparationPage> {
            calls++; return Result.success(HomePreparationPage(emptyList(), 0, page, pageSize))
        }
        override suspend fun calendar(range: HomePreparationDateRange): Result<List<HomePreparationDay>> {
            calls++; return Result.success(emptyList())
        }
    }
}
