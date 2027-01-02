package com.coffeepeek.admin.di.homecheckin

import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.shop.CheckInTestSessions
import com.coffeepeek.feature.checkinhistory.domain.model.*
import com.coffeepeek.feature.checkinhistory.domain.repository.CheckInHistoryRepository
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.repository.DiscoveryRepository
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShop
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShopsOrigin
import com.coffeepeek.feature.shop.domain.model.BranchShelf
import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class AppCheckInCreateShopsTest {
    private val here = Coordinates(53.9, 27.56)
    private var visits = emptyList<PersonalCheckIn>()
    private var nearby = emptyList<ShopSummary>()
    private var position: Coordinates? = here
    private val queries = mutableListOf<ShopQuery>()

    private suspend fun load() = AppCheckInCreateShops(history, details, discovery, { position }) { "${it.toInt()} m" }
        .load(CheckInHistorySession(CheckInTestSessions()))

    @Test fun theTwoLastVisitedPlacesAreOfferedWithoutASearch() = runTest {
        visits = listOf(visit("old", "2026-11-01"), visit("last", "2026-11-12"), visit("before", "2026-11-10"))
        val shops = load().getOrThrow()
        assertEquals(CheckInCreateShopsOrigin.Recent, shops.origin)
        assertEquals(listOf("last", "before"), shops.items.map { it.id })
        assertTrue(queries.isEmpty())
    }

    @Test fun anAccountWithoutVisitsGetsTheNearestPlacesButNotAnotherCity() = runTest {
        nearby = listOf(ShopSummary("near", "Near", distanceMeters = 350.0), ShopSummary("far", "Far", distanceMeters = 200_000.0))
        val shops = load().getOrThrow()
        assertEquals(CheckInCreateShopsOrigin.Nearby, shops.origin)
        assertEquals(listOf(CheckInCreateShop("near", "Near", "350 m")), shops.items)
        assertEquals(here, queries.single().origin)
    }

    @Test fun withoutAPositionOrVisitsTheMenuHasNoPlaces() = runTest {
        position = null
        assertTrue(load().getOrThrow().items.isEmpty())
        assertTrue(queries.isEmpty())
    }

    private val history = object : CheckInHistoryRepository {
        override suspend fun page(page: Int, pageSize: Int) = Result.success(CheckInHistoryPage(visits, visits.size, page, pageSize))
        override suspend fun period(period: HistoryPeriod) = Result.success(emptyList<PersonalCheckIn>())
    }
    private val details = object : ShopDetailsRepository {
        override suspend fun getSimilarShops(slug: String) = Result.success(emptyList<com.coffeepeek.feature.shop.domain.model.SimilarShop>())
        override suspend fun getCoffeeShelf(slug: String) = Result.failure<BranchShelf>(IllegalStateException("No shelf"))
        override suspend fun getDetails(shopId: String) = Result.failure<ShopDetails>(IllegalStateException("Offline"))
    }
    private val discovery = object : DiscoveryRepository {
        override suspend fun search(query: ShopQuery): Result<Paged<ShopSummary>> {
            queries += query
            return Result.success(Paged(nearby, nearby.size, 1, 1))
        }
        override suspend fun mapContent(bounds: MapBounds, zoom: Float, criteria: DiscoveryCriteria) = error("The menu has no map")
        override suspend fun catalogs() = error("The menu has no filters")
    }

    private fun visit(slug: String, day: String) = PersonalCheckIn(
        id = slug, shop = HistoryAddress(slug, "/shops/$slug"), shopName = slug,
        author = null, username = "", note = "", createdAt = "${day}T10:00:00Z", visitedAt = "${day}T10:00:00Z",
        rating = null, photoUrls = emptyList(), drink = null,
        visibility = HistoryVisibility.Private, moderation = HistoryModeration.Approved,
        contentRevision = 0, rejectionReason = null, helpfulCount = 0, isHelpfulByCurrentUser = false,
    )
}
