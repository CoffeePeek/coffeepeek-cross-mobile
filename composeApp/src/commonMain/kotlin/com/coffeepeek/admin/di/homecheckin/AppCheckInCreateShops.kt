package com.coffeepeek.admin.di.homecheckin

import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.discovery.AppDiscoveryLocation
import com.coffeepeek.admin.di.discovery.RecentCheckInShops
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.checkinhistory.domain.repository.CheckInHistoryRepository
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.ShopQuery
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.domain.repository.DiscoveryRepository
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import com.coffeepeek.feature.discovery.impl.discoveryDistanceText
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShop
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShopsOrigin
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

private const val MENU_SHOPS = 2
private const val NEARBY_METERS = 10_000.0

/**
 * The coffee shops of the create menu: the last visited ones, or the nearest ones for an account without visits.
 * Never asks for the location permission; without shops the menu leads to the full choice.
 */
internal class AppCheckInCreateShops(
    private val history: CheckInHistoryRepository,
    private val details: ShopDetailsRepository,
    private val discovery: DiscoveryRepository,
    private val locate: suspend () -> Coordinates?,
    private val distanceText: suspend (Double) -> String = ::discoveryDistanceText,
) {
    constructor(history: CheckInHistoryRepository, details: ShopDetailsRepository, discovery: DiscoveryRepository,
        location: AppDiscoveryLocation) : this(history, details, discovery, location::locate)

    suspend fun load(lease: CheckInHistorySession): Result<CheckInCreateShops> = lease.withCurrentAccount {
        requestResult { coroutineScope {
            val here = async { locate() }
            val recent = RecentCheckInShops(history, details).load(MENU_SHOPS).getOrThrow()
            if (recent.isNotEmpty()) CheckInCreateShops(CheckInCreateShopsOrigin.Recent, recent.toMenu(here.await()))
            else CheckInCreateShops(CheckInCreateShopsOrigin.Nearby, nearest(here.await()))
        } }
    }

    private suspend fun nearest(here: Coordinates?): List<CheckInCreateShop> {
        if (here == null) return emptyList()
        return discovery.search(ShopQuery(origin = here, pageSize = MENU_SHOPS)).getOrThrow().items
            .filter { shop -> shop.metersFrom(here)?.let { it <= NEARBY_METERS } == true }.toMenu(here)
    }

    private suspend fun List<ShopSummary>.toMenu(here: Coordinates?) =
        map { CheckInCreateShop(it.id, it.title, it.metersFrom(here)?.let { meters -> distanceText(meters) }) }

    private fun ShopSummary.metersFrom(here: Coordinates?) = distanceMeters ?: distanceMeters(here, coordinates)
}
