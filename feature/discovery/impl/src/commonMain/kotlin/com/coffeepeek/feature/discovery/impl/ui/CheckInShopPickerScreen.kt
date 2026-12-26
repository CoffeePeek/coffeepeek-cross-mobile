package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold as Scaffold
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.api.MapCanvasCallbacks
import com.coffeepeek.feature.discovery.api.MapFocus
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.impl.map.MapAction
import com.coffeepeek.feature.discovery.impl.map.MapState
import com.coffeepeek.feature.discovery.impl.map.MapViewModel
import com.coffeepeek.feature.discovery.impl.search.*
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun CheckInShopPickerScreen(
    search: SearchViewModel, map: MapViewModel, host: DiscoveryHost,
    onBack: () -> Unit,
    onClose: () -> Unit, onSelect: (String, MapFocus?) -> Unit, onSignIn: () -> Unit, modifier: Modifier,
    returnTo: MapFocus? = null,
) {
    val state by search.state.collectAsStateWithLifecycle()
    val select by rememberUpdatedState(onSelect)
    val signIn by rememberUpdatedState(onSignIn)
    var showMap by rememberSaveable { mutableStateOf(returnTo != null) }
    var mapFocus by remember { mutableStateOf(returnTo) }
    host.locationPermission(state.locationPermissionRequest,
        { search.onAction(SearchAction.LocationGranted) }, { search.onAction(SearchAction.LocationDenied) },
        { search.onAction(SearchAction.LocationPermanentlyDenied) })
    LaunchedEffect(search, map, showMap) {
        search.onAction(SearchAction.PresentationChanged(!showMap))
        if (showMap) map.onAction(MapAction.SyncCriteria(search.state.value.criteria))
        map.onAction(MapAction.PresentationChanged(showMap))
        if (showMap) search.state.map { it.criteria }.distinctUntilChanged().collect { map.onAction(MapAction.SyncCriteria(it)) }
    }
    LaunchedEffect(search) {
        search.events.collect { event ->
            when (event) {
                is SearchEvent.OpenShop -> select(event.shopId, null)
                SearchEvent.SignInRequired -> signIn()
            }
        }
    }
    CoffeePeekBackHandler(onBack = { if (showMap) showMap = false else onBack() })
    CheckInShopPickerContent(state, showMap, { showMap = it }, search::onAction, onClose, modifier, host.reduceMotion(),
        host.openLocationSettings, onBack = onBack) { mapModifier ->
        MapScreen(map, host, { id -> select(id, map.state.value.focusOn(id)) }, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(), mapFocus, { mapFocus = null }, mapModifier,
            onOpenFilters = null, onSearchAction = search::onAction, picker = MapPickerActions { showMap = false })
    }
}

@Composable
internal fun CheckInShopPickerContent(
    state: SearchState, showMap: Boolean, onShowMap: (Boolean) -> Unit,
    onAction: (SearchAction) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier,
    reduceMotion: Boolean = false, openSettings: () -> Unit = {}, onBack: () -> Unit = onClose,
    mapContent: @Composable (Modifier) -> Unit = {},
) {
    val list = rememberLazyListState()
    val results = state.checkInShopPickerResults()
    LaunchedEffect(results.query, results.nearby) { list.scrollToItem(0) }
    if (showMap) return mapContent(modifier.fillMaxSize())
    Scaffold(modifier = modifier, topBar = { PickerHeader(onBack, onClose) },
        containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
            PickerSearchControls(state, { onShowMap(true) }, onAction)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                CheckInShopPickerList(state, onAction, list, Modifier.fillMaxSize(), reduceMotion)
                PickerLocationNotice(state, reduceMotion, onAction, openSettings,
                    Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
private fun PickerSearchControls(state: SearchState, onOpenMap: () -> Unit, onAction: (SearchAction) -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissInput: () -> Unit = {
        focus.clearFocus(force = true)
        keyboard?.hide()
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        CoffeePeekSearchField(state.query, { onAction(SearchAction.Query(it)) },
            placeholder = stringResource(Res.string.discovery_picker_search),
            clearDescription = stringResource(Res.string.discovery_search_clear),
            onSearch = dismissInput, modifier = Modifier.weight(1f))
        PickerMapButton { dismissInput(); onOpenMap() }
    }
}

@Composable
private fun PickerMapButton(onClick: () -> Unit) {
    val description = stringResource(Res.string.discovery_picker_map)
    CoffeePeekFilledButton(onClick, Modifier.size(CoffeePeekDimens.buttonHeight).semantics { contentDescription = description },
        shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
        CoffeePeekIcon(CoffeePeekIcons.Map, null, Modifier.size(22.dp))
    }
}

@Composable
private fun PickerLocationNotice(state: SearchState, reduceMotion: Boolean, onAction: (SearchAction) -> Unit,
    openSettings: () -> Unit, modifier: Modifier) {
    val duration = if (reduceMotion) 0 else 150
    AnimatedVisibility(state.nearbyRequested || state.locationUnavailable || state.locationSettingsNeeded, modifier,
        enter = fadeIn(tween(duration)), exit = fadeOut(tween(duration))) {
        DiscoveryLocationNotice(state.nearbyRequested, { onAction(SearchAction.DismissLocationFailure) },
            onOpenSettings = if (state.locationSettingsNeeded) openSettings else null)
    }
}

@Composable
private fun PickerHeader(onBack: () -> Unit, onClose: () -> Unit) {
    val close = stringResource(Res.string.discovery_picker_close_description)
    CoffeePeekTopBar(stringResource(Res.string.discovery_picker_title), stringResource(Res.string.discovery_picker_back),
        Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(close) {
                onClose()
                true
            })
        }, onBack = onBack)
}

@Composable
private fun CheckInShopPickerPreview(dark: Boolean, showMap: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val state = SearchState(isLoading = false, shops = listOf(ShopSummary(id = "preview", title = "CoffeePeek")),
        pickerRecentShops = listOf(ShopSummary(id = "recent", title = "The Coffee Room")))
    CheckInShopPickerContent(state, showMap, {}, {}, {}, openSettings = {}) { mapModifier ->
        MapContent(MapState(), DiscoveryHost(), MapCanvasCallbacks({ _, _ -> }, {}, {}, {}, {}, {}),
            0.dp, {}, {}, mapModifier, onOpenFilters = null, onSearchAction = {}, picker = MapPickerActions({}))
    }
}

@Preview @Composable private fun CheckInShopPickerLightPreview() = CheckInShopPickerPreview(false)
@Preview @Composable private fun CheckInShopPickerDarkPreview() = CheckInShopPickerPreview(true)
@Preview @Composable private fun CheckInShopPickerMapLightPreview() = CheckInShopPickerPreview(false, showMap = true)
@Preview @Composable private fun CheckInShopPickerMapDarkPreview() = CheckInShopPickerPreview(true, showMap = true)
