package com.coffeepeek.feature.discovery.impl.ui

import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.domain.rules.searchText
import com.coffeepeek.feature.discovery.domain.rules.visibleShops
import com.coffeepeek.feature.discovery.impl.search.SearchState
import com.coffeepeek.feature.discovery.impl.search.matchesPickerQuery

/** The scroll position follows accepted results, while typed criteria can still be pending. */
internal data class CheckInShopPickerResults(val query: String?, val nearby: Boolean, val pending: Boolean)

internal fun SearchState.checkInShopPickerResults(): CheckInShopPickerResults {
    val applied = pickerResultCriteria
    return CheckInShopPickerResults(searchText(applied?.text.orEmpty()), applied?.searchQuery()?.origin != null,
        (applied?.matchesPickerQuery(criteria) != true || waitsForRecents()) && error == null)
}

private fun SearchState.waitsForRecents() = pickerRecentsLoading && searchText(query) == null

internal enum class CheckInShopPickerHeading { Nearby, Shops }

/**
 * What both platforms list: visited places and the rest while nothing is typed, only the matches afterwards.
 * [offersNearest] adds the way to the nearest shops while the position is unknown.
 */
internal data class CheckInShopPickerSections(
    val recent: List<ShopSummary>, val shops: List<ShopSummary>, val heading: CheckInShopPickerHeading?, val offersNearest: Boolean,
)

internal fun SearchState.checkInShopPickerSections(): CheckInShopPickerSections {
    val results = checkInShopPickerResults()
    val browse = searchText(query) == null && results.query == null
    val recent = if (browse) pickerRecentShops.distinctBy(ShopSummary::id) else emptyList()
    val recentIds = recent.mapTo(mutableSetOf(), ShopSummary::id)
    val rest = if (waitsForRecents()) emptyList() else visibleShops(shops, pickerResultCriteria?.filters ?: filters).distinctBy(ShopSummary::id).filterNot { it.id in recentIds }
    val heading = if (results.nearby) CheckInShopPickerHeading.Nearby else CheckInShopPickerHeading.Shops
    return CheckInShopPickerSections(recent, rest, heading.takeIf { browse && rest.isNotEmpty() },
        offersNearest = browse && userLocation == null && !nearbyRequested)
}
