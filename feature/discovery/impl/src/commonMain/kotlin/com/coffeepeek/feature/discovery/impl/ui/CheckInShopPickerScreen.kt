package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold as Scaffold
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.api.CheckInShopPickerActions
import com.coffeepeek.feature.discovery.api.DiscoveryHost
import com.coffeepeek.feature.discovery.api.MapCanvasCallbacks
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
    search: SearchViewModel, map: MapViewModel, host: DiscoveryHost, actions: CheckInShopPickerActions, modifier: Modifier,
    firstCheckIn: Boolean,
) {
    val state by search.state.collectAsStateWithLifecycle()
    val current by rememberUpdatedState(actions)
    var showMap by rememberSaveable { mutableStateOf(false) }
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
                is SearchEvent.OpenShop -> current.onSelectShop(event.shopId)
                SearchEvent.SignInRequired -> current.onSignIn()
            }
        }
    }
    CoffeePeekBackHandler(onBack = actions.onBack)
    CheckInShopPickerContent(state, showMap, { showMap = it }, search::onAction, actions, modifier, host.reduceMotion(),
        host.openLocationSettings, firstCheckIn) { mapModifier ->
        MapScreen(map, host, actions.onSelectShop, 0.dp, null, {}, mapModifier,
            onOpenFilters = null, onSearchAction = search::onAction, showSearchField = false)
    }
}

@Composable
internal fun CheckInShopPickerContent(
    state: SearchState, showMap: Boolean, onShowMap: (Boolean) -> Unit,
    onAction: (SearchAction) -> Unit, actions: CheckInShopPickerActions, modifier: Modifier = Modifier,
    reduceMotion: Boolean = false, openSettings: () -> Unit = {}, firstCheckIn: Boolean = false,
    mapContent: @Composable (Modifier) -> Unit = {},
) {
    val list = rememberLazyListState()
    val results = state.checkInShopPickerResults()
    LaunchedEffect(results.query, results.nearby) { list.scrollToItem(0) }
    Scaffold(modifier = modifier, topBar = { PickerHeader(actions.onBack, actions.onClose) },
        containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
            if (firstCheckIn) FirstCheckInHint()
            PickerSearchControls(state, showMap, onShowMap, onAction, actions)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (showMap) mapContent(Modifier.fillMaxSize())
                else CheckInShopPickerList(state, onAction, list, Modifier.fillMaxSize(), reduceMotion)
                PickerLocationNotice(state, reduceMotion, onAction, openSettings,
                    Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

/** Shown once, to a person who has just registered: why the app asks about a coffee shop. */
@Composable
private fun FirstCheckInHint() = Text(stringResource(Res.string.discovery_picker_first_hint),
    Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2),
    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun PickerSearchControls(
    state: SearchState, showMap: Boolean, onShowMap: (Boolean) -> Unit, onAction: (SearchAction) -> Unit,
    actions: CheckInShopPickerActions,
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissInput: () -> Unit = {
        focus.clearFocus(force = true)
        keyboard?.hide()
    }
    CoffeePeekSearchField(state.query, { onAction(SearchAction.Query(it)) },
        placeholder = stringResource(Res.string.discovery_picker_search),
        clearDescription = stringResource(Res.string.discovery_search_clear),
        onSearch = dismissInput,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2))
    PickerFilters(state, showMap, { visible ->
        dismissInput()
        onShowMap(visible)
    }, onAction, actions)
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
    Column(Modifier.fillMaxWidth().semantics {
        customActions = listOf(CustomAccessibilityAction(close) {
            onClose()
            true
        })
    }) {
        CoffeePeekTopBar(stringResource(Res.string.discovery_picker_title),
            stringResource(Res.string.discovery_search_cancel), onBack = onBack)
        CoffeePeekCheckInProgress(step = 1, total = 3, stepLabel = stringResource(Res.string.discovery_picker_step, 1, 3),
            modifier = Modifier.fillMaxWidth().padding(bottom = CoffeePeekDimens.spacing2))
    }
}

@Composable
private fun PickerFilters(state: SearchState, showMap: Boolean, onShowMap: (Boolean) -> Unit, onAction: (SearchAction) -> Unit,
    actions: CheckInShopPickerActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4)
        .horizontalScroll(rememberScrollState()).padding(vertical = CoffeePeekDimens.spacing2),
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        CoffeePeekFilterChip(
            selected = (state.filters.nearbyOnly || state.nearbyRequested) && !showMap, onClick = {
                val action = pickerNearbyAction(showMap, state.filters.nearbyOnly)
                onShowMap(false)
                action?.let(onAction)
            }, label = stringResource(Res.string.discovery_picker_nearby), leadingIcon = CoffeePeekIcons.Location)
        CoffeePeekFilterChip(selected = showMap, onClick = { onShowMap(!showMap) },
            label = stringResource(if (showMap) Res.string.discovery_picker_list else Res.string.discovery_picker_map),
            leadingIcon = if (showMap) CoffeePeekIcons.Search else CoffeePeekIcons.Map)
        CoffeePeekFilterChip(selected = false, onClick = actions.onHome,
            label = stringResource(Res.string.discovery_picker_home), leadingIcon = CoffeePeekIcons.TakeawayCup)
        CoffeePeekFilterChip(selected = false, onClick = actions.onShelfBag,
            label = stringResource(Res.string.discovery_picker_shelf), leadingIcon = CoffeePeekIcons.Camera)
    }
}

@Composable
private fun CheckInShopPickerPreview(dark: Boolean, showMap: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val state = SearchState(isLoading = false, shops = listOf(ShopSummary(id = "preview", title = "CoffeePeek")),
        pickerRecentShops = listOf(ShopSummary(id = "recent", title = "The Coffee Room")))
    CheckInShopPickerContent(state, showMap, {}, {}, CheckInShopPickerActions({}, {}, {}, {}, {}, {})) { mapModifier ->
        MapContent(MapState(), DiscoveryHost(), MapCanvasCallbacks({ _, _ -> }, {}, {}, {}, {}, {}),
            0.dp, {}, {}, mapModifier, onOpenFilters = null, onSearchAction = {}, showSearchField = false)
    }
}

@Preview @Composable private fun CheckInShopPickerLightPreview() = CheckInShopPickerPreview(false)
@Preview @Composable private fun CheckInShopPickerDarkPreview() = CheckInShopPickerPreview(true)
@Preview @Composable private fun CheckInShopPickerMapLightPreview() = CheckInShopPickerPreview(false, showMap = true)
@Preview @Composable private fun CheckInShopPickerMapDarkPreview() = CheckInShopPickerPreview(true, showMap = true)
