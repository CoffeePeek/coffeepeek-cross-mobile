package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** The parts of the screen the application measures: an element asks for its exposure to be tracked. */
enum class DiscoveryExposure { Search, Filters, ShopCatalog, Favorite, MapPreview, MapFull }

/**
 * Platform and application integration only. Feature UI owns images, catalog visuals and resources.
 * Defaults keep previews and tests free of application services.
 */
class DiscoveryHost(
    val contentReady: @Composable (canonicalPath: String?, loaded: Boolean) -> Unit = { _, _ -> },
    val exposure: (Modifier, DiscoveryExposure) -> Modifier = { modifier, _ -> modifier },
    val haptic: () -> Unit = {},
    /** The application's map: it draws [MapCanvasState] and reports through [MapCanvasCallbacks]. */
    /** Keeps native content (the map) mounted but paused and not placed while hidden. */
    val retained: @Composable (visible: Boolean, content: @Composable () -> Unit) -> Unit = { visible, content -> if (visible) content() },
    /** A positive key requests location after a map interaction; zero never prompts. Refusals are remembered by the host.
     *  [onPermanentlyDenied] fires when the system will not ask again and the user must visit the app settings. */
    val locationPermission: @Composable (requestKey: Int, onGranted: () -> Unit, onDenied: () -> Unit, onPermanentlyDenied: () -> Unit) -> Unit = { _, _, _, _ -> },
    /** Opens the system screen where the location permission can be re-enabled, for the permanent-denial dead end. */
    val openLocationSettings: () -> Unit = {},
    val reduceMotion: @Composable () -> Boolean = { false },
    val mapCanvas: @Composable (state: MapCanvasState, callbacks: MapCanvasCallbacks, modifier: Modifier) -> Unit = { _, _, _ -> },
    /** Whether the retained tab is actually visible; the application supplies its existing visibility guard. */
    val isVisible: @Composable () -> Boolean = { true },
    /** Optional app integration while the visible discovery landing screen is ready and idle. */
    val onIdle: @Composable () -> Unit = {},
)

/** What the roaster sections need to know about the search to filter themselves. */
class DiscoveryRoasterContext(val query: String, val selectedRoasterIds: Set<String>, val favoritesOnly: Boolean)

/** The roaster owner's pieces the tab embeds; the application fills them from the roaster renderer. */
class DiscoveryRoasterSlots(
    /** The section under «Обжарщики» in discovery and text search. */
    val preview: @Composable (DiscoveryRoasterContext) -> Unit,
    /** The full roaster search laid over the tab; [onCancel] closes it and clears the search. */
    val search: @Composable (context: DiscoveryRoasterContext, onQueryChange: (String) -> Unit, onCancel: () -> Unit) -> Unit,
    /** Null while loading or unavailable; lets matching shops precede an empty roaster section. */
    val hasResults: @Composable (DiscoveryRoasterContext) -> Boolean? = { null },
    /** Secondary contribution action after an empty text search; navigation remains app-owned. */
    val onAdd: () -> Unit = {},
)

/**
 * The whole discovery tab: the search with its header and quick filters, the discovery content (the mini map that expands to the full screen, the shops,
 * the roaster section) while nothing is searched, the results otherwise, and the roaster search over it. The caller owns navigation and the ViewModel store.
 */
interface DiscoveryTabEntry {
    @Composable
    fun Content(
        onOpenShop: (slug: String) -> Unit,
        onSignIn: () -> Unit,
        onAddShop: () -> Unit,
        /** Tells the host that the map covers the screen, so it can hide the floating navigation. */
        onMapExpandedChange: (Boolean) -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        /** A shop to bring into view on the expanded map; [onFocusConsumed] tells the caller it was taken. */
        focus: MapFocus?,
        onFocusConsumed: () -> Unit,
        /** Transient taps on the already selected Search tab; ordinary tab changes must not emit. */
        reselections: kotlinx.coroutines.flow.Flow<Unit>,
        // Keep callbacks explicit: abstract composable defaults trigger Native linkage bug KT-82808.
        onContinueCheckIn: (() -> Unit)?,
        onOpenEditorialCollection: (String) -> Unit,
    )

    @Composable
    fun SearchContent(
        onOpenShop: (slug: String) -> Unit,
        onSignIn: () -> Unit,
        onAddShop: () -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        reselections: kotlinx.coroutines.flow.Flow<Unit>,
        onContinueCheckIn: (() -> Unit)?,
        onOpenEditorialCollection: (String) -> Unit,
    )

    @Composable
    fun MapContent(
        onOpenShop: (slug: String) -> Unit,
        onSignIn: () -> Unit,
        modifier: Modifier,
        bottomClearance: Dp,
        focus: MapFocus?,
        onFocusConsumed: () -> Unit,
    )
}
