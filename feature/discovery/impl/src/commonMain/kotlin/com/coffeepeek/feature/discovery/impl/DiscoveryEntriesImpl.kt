package com.coffeepeek.feature.discovery.impl

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.feature.discovery.api.DiscoveryAccount
import com.coffeepeek.feature.discovery.api.DiscoveryAnalytics
import com.coffeepeek.feature.discovery.api.DiscoveryCity
import com.coffeepeek.feature.discovery.api.DiscoveryFavorites
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.api.DiscoveryLocation
import com.coffeepeek.feature.discovery.api.DiscoveryRoasterSlots
import com.coffeepeek.feature.discovery.api.DiscoveryShopDetails
import com.coffeepeek.feature.discovery.api.EditorialCollectionsEntry
import com.coffeepeek.feature.discovery.api.DiscoveryTabEntry
import com.coffeepeek.feature.discovery.api.MapFocus
import com.coffeepeek.feature.discovery.domain.repository.DiscoveryRepository
import com.coffeepeek.feature.discovery.impl.map.MapViewModel
import com.coffeepeek.feature.discovery.impl.search.SearchViewModel
import com.coffeepeek.feature.discovery.impl.ui.DiscoveryMapTab
import com.coffeepeek.feature.discovery.impl.ui.DiscoverySearchTab
import com.coffeepeek.feature.discovery.impl.ui.DiscoveryTab
import com.coffeepeek.feature.discovery.impl.ui.TabCallbacks

/**
 * The whole discovery tab (search, mini map that expands, shops, roaster sections). The two ViewModels live in the destination's store, so the query,
 * the filters, the camera and the selection survive a shop opened on top.
 */
fun createDiscoveryTabEntry(
    repository: DiscoveryRepository,
    favorites: DiscoveryFavorites,
    city: DiscoveryCity,
    location: DiscoveryLocation,
    account: DiscoveryAccount,
    shopDetails: DiscoveryShopDetails,
    analytics: DiscoveryAnalytics,
    host: DiscoveryHost,
    roasters: DiscoveryRoasterSlots,
    editorial: EditorialCollectionsEntry,
): DiscoveryTabEntry {
    return DiscoveryTabEntryImpl(repository, favorites, city, location, account, shopDetails, analytics, host, roasters, editorial)
}

private class DiscoveryTabEntryImpl(
    private val repository: DiscoveryRepository,
    private val favorites: DiscoveryFavorites,
    private val city: DiscoveryCity,
    private val location: DiscoveryLocation,
    private val account: DiscoveryAccount,
    private val shopDetails: DiscoveryShopDetails,
    private val analytics: DiscoveryAnalytics,
    private val host: DiscoveryHost,
    private val roasters: DiscoveryRoasterSlots,
    private val editorial: EditorialCollectionsEntry,
) : DiscoveryTabEntry {
    @Composable
    override fun Content(
        onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit,
        onAddShop: () -> Unit,
        onMapExpandedChange: (Boolean) -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        focus: MapFocus?,
        onFocusConsumed: () -> Unit,
        reselections: kotlinx.coroutines.flow.Flow<Unit>,
        onContinueCheckIn: (() -> Unit)?,
        onOpenEditorialCollection: (String) -> Unit,
    ) {
        DiscoveryTab(
            viewModel(key = "discovery-search") { SearchViewModel(repository, favorites, city, location, account, analytics) },
            viewModel(key = "discovery-map") { MapViewModel(repository, location, shopDetails, analytics, account, favorites) },
            host, roasters, analytics,
            TabCallbacks(onOpenShop, onSignIn, onAddShop, onMapExpandedChange, onFocusConsumed, reselections,
                onContinueCheckIn,
                onOpenEditorialCollection = onOpenEditorialCollection),
            bottomClearance, focus, modifier, editorial,
        )
    }

    @Composable
    override fun SearchContent(
        onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit,
        onAddShop: () -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        reselections: kotlinx.coroutines.flow.Flow<Unit>,
        onContinueCheckIn: (() -> Unit)?,
        onOpenEditorialCollection: (String) -> Unit,
    ) {
        DiscoverySearchTab(
            searchViewModel = viewModel(key = "discovery-list-search") {
                SearchViewModel(repository, favorites, city, location, account, analytics)
            },
            host = host,
            roasters = roasters,
            analytics = analytics,
            callbacks = TabCallbacks(
                onOpenShop = onOpenShop,
                onSignIn = onSignIn,
                onAddShop = onAddShop,
                onMapExpandedChange = {},
                onFocusConsumed = {},
                reselections = reselections,
                onContinueCheckIn = onContinueCheckIn,
                onOpenEditorialCollection = onOpenEditorialCollection,
            ),
            bottomClearance = bottomClearance,
            modifier = modifier,
            editorial = editorial,
        )
    }

    @Composable
    override fun MapContent(
        onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        focus: MapFocus?,
        onFocusConsumed: () -> Unit,
    ) {
        DiscoveryMapTab(
            searchViewModel = viewModel(key = "discovery-map-search") {
                SearchViewModel(repository, favorites, city, location, account, analytics)
            },
            mapViewModel = viewModel(key = "discovery-map") {
                MapViewModel(repository, location, shopDetails, analytics, account, favorites)
            },
            host = host,
            onOpenShop = onOpenShop,
            onSignIn = onSignIn,
            bottomClearance = bottomClearance,
            focus = focus,
            onFocusConsumed = onFocusConsumed,
            modifier = modifier,
        )
    }
}
