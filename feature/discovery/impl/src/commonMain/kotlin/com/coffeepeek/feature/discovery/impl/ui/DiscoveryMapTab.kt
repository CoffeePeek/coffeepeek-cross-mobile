package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.api.MapCanvasCallbacks
import com.coffeepeek.feature.discovery.api.MapFocus
import com.coffeepeek.feature.discovery.impl.map.MapAction
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.map.MapViewModel
import com.coffeepeek.feature.discovery.impl.search.SearchAction
import com.coffeepeek.feature.discovery.impl.search.SearchEvent
import com.coffeepeek.feature.discovery.impl.search.SearchState
import com.coffeepeek.feature.discovery.impl.search.SearchViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun DiscoveryMapTab(
    searchViewModel: SearchViewModel,
    mapViewModel: MapViewModel,
    host: DiscoveryHost,
    onOpenShop: (String) -> Unit,
    onSignIn: () -> Unit,
    bottomClearance: Dp,
    focus: MapFocus?,
    onFocusConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(searchViewModel, mapViewModel) {
        searchViewModel.state.map { it.criteria }.distinctUntilChanged().collect {
            mapViewModel.onAction(MapAction.SyncCriteria(it))
        }
    }
    MapTabSearchEvents(searchViewModel, onOpenShop, onSignIn)
    host.locationPermission(
        searchState.locationPermissionRequest,
        { searchViewModel.onAction(SearchAction.LocationGranted) },
        { searchViewModel.onAction(SearchAction.LocationDenied) },
        { searchViewModel.onAction(SearchAction.LocationPermanentlyDenied) },
    )
    MapTabPresentation(host.isVisible()) { active ->
        mapViewModel.onAction(MapAction.PresentationChanged(active))
    }
    DiscoveryMapTabSurface(
        searchState = searchState,
        host = host,
        bottomClearance = bottomClearance,
        onSearchAction = searchViewModel::onAction,
        modifier = modifier,
    ) {
        MapScreen(
            viewModel = mapViewModel,
            host = host,
            onOpenShop = onOpenShop,
            bottomClearance = bottomClearance,
            focus = focus,
            onFocusConsumed = onFocusConsumed,
            isPreview = false,
            onToggleExpand = null,
            onOpenFilters = { searchViewModel.onAction(SearchAction.ToggleFilters) },
            onSearchAction = searchViewModel::onAction,
        )
    }
}

@Composable
internal fun DiscoveryMapTabSurface(
    searchState: SearchState,
    host: DiscoveryHost,
    bottomClearance: Dp,
    onSearchAction: (SearchAction) -> Unit,
    modifier: Modifier = Modifier,
    mapContent: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        mapContent()
        if (searchState.showFilters) FilterSheet(searchState, onSearchAction)
        if (host.isVisible() && !searchState.showFilters &&
            (searchState.nearbyRequested || searchState.locationUnavailable || searchState.locationSettingsNeeded)
        ) {
            DiscoveryLocationNotice(
                pending = searchState.nearbyRequested,
                onDismiss = { onSearchAction(SearchAction.DismissLocationFailure) },
                onOpenSettings = if (searchState.locationSettingsNeeded) host.openLocationSettings else null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomClearance + 24.dp),
            )
        }
    }
}

@Composable
private fun MapTabSearchEvents(
    viewModel: SearchViewModel,
    onOpenShop: (String) -> Unit,
    onSignIn: () -> Unit,
) {
    val currentOpenShop by rememberUpdatedState(onOpenShop)
    val currentSignIn by rememberUpdatedState(onSignIn)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SearchEvent.OpenShop -> currentOpenShop(event.shopId)
                SearchEvent.SignInRequired -> currentSignIn()
            }
        }
    }
}

@Composable
private fun MapTabPresentation(visible: Boolean, onChange: (Boolean) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val callback by rememberUpdatedState(onChange)
    DisposableEffect(lifecycle, visible) {
        fun report() {
            val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            callback(visible && resumed)
        }
        val observer = LifecycleEventObserver { _, _ -> report() }
        lifecycle.addObserver(observer)
        report()
        onDispose {
            lifecycle.removeObserver(observer)
            callback(false)
        }
    }
}

@Composable
private fun DiscoveryMapTabPreview(darkTheme: Boolean) = CoffeePeekTheme(darkTheme = darkTheme) {
    DiscoveryMapTabSurface(
        searchState = SearchState(isLoading = false),
        host = DiscoveryHost(),
        bottomClearance = 70.dp,
        onSearchAction = {},
    ) {
        MapContent(
            state = MapState(),
            host = DiscoveryHost(),
            canvasCallbacks = MapCanvasCallbacks({ _, _ -> }, {}, {}, {}, {}, {}),
            bottomClearance = 70.dp,
            dismissInput = {},
            onAction = {},
            isPreview = false,
            onToggleExpand = null,
            onOpenFilters = {},
            onSearchAction = {},
        )
    }
}

@Preview
@Composable
private fun DiscoveryMapTabLightPreview() = DiscoveryMapTabPreview(false)

@Preview
@Composable
private fun DiscoveryMapTabDarkPreview() = DiscoveryMapTabPreview(true)
