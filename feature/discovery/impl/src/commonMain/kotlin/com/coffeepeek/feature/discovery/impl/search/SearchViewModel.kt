package com.coffeepeek.feature.discovery.impl.search

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.discovery.api.DiscoveryAccount
import com.coffeepeek.feature.discovery.api.DiscoveryAnalytics
import com.coffeepeek.feature.discovery.api.DiscoveryCity
import com.coffeepeek.feature.discovery.api.DiscoveryCitySelection
import com.coffeepeek.feature.discovery.api.DiscoveryFavorites
import com.coffeepeek.feature.discovery.api.DiscoveryGate
import com.coffeepeek.feature.discovery.api.DiscoveryLocation
import com.coffeepeek.feature.discovery.api.DiscoveryRecentShops
import com.coffeepeek.feature.discovery.api.FilterAction
import com.coffeepeek.feature.discovery.api.GeolocationOutcome
import com.coffeepeek.feature.discovery.api.SearchRun
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.DiscoveryCriteria
import com.coffeepeek.feature.discovery.domain.model.DiscoveryFailure
import com.coffeepeek.feature.discovery.domain.model.DiscoveryFilters
import com.coffeepeek.feature.discovery.domain.model.ShopSummary
import com.coffeepeek.feature.discovery.domain.model.Paged
import com.coffeepeek.feature.discovery.domain.repository.DiscoveryRepository
import com.coffeepeek.feature.discovery.domain.rules.distanceMeters
import com.coffeepeek.feature.discovery.domain.rules.searchText
import com.coffeepeek.feature.discovery.domain.rules.withFavoriteMembership
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val PAGE_SIZE = 20
private const val QUERY_DEBOUNCE_MS = 400L
private const val PLACEMENT = "discovery"
private const val PICKER_MOVE_METERS = 100.0
private const val PICKER_RECENTS_WAIT_MS = 1_500L

internal enum class SearchPurpose { Discovery, CheckInPicker }

/**
 * The shop search as the previous feed kept it (the debounced query, the filters, the city, nearby, paging, the optimistic favorite), with three differences.
 * One account at a time: a change of account drops the visited and favorites filters and reloads, a guest is sent to sign in for them. A query typed in the first
 * debounce window is no longer swallowed. Failed searches retain their error while UI presents localized retry copy.
 */
@OptIn(FlowPreview::class)
internal class SearchViewModel(
    private val repository: DiscoveryRepository,
    private val favorites: DiscoveryFavorites,
    private val city: DiscoveryCity,
    private val location: DiscoveryLocation,
    private val account: DiscoveryAccount,
    private val analytics: DiscoveryAnalytics,
    private val purpose: SearchPurpose = SearchPurpose.Discovery,
    private val recentShops: DiscoveryRecentShops? = null,
) : MviViewModel<SearchState, SearchAction, SearchEvent>(SearchState(nearestFirst = purpose == SearchPurpose.CheckInPicker)) {
    private val queries = MutableSharedFlow<String>(extraBufferCapacity = 64)
    private val favoriteGuard = Mutex()
    private var origin: Coordinates? = null

    /** The position the shown list was ordered from: its next pages keep it, or shops would repeat and go missing. */
    private var rankingPoint: Coordinates? = null
    private var cityReady = false
    private var accountSeen = false
    private var generation = 0L
    private var favoriteFailureSequence = 0L
    private var favoriteIds: Set<String>? = null
    private var requestedText: String? = null
    private var catalogJob: Job? = null
    private var loadJob: Job? = null
    private var locationTimeout: Job? = null
    private var recentJob: Job? = null
    private var searchPresented = purpose == SearchPurpose.CheckInPicker
    private var presentationVersion = 0L
    private var lastSearchResult: Pair<DiscoveryCriteria, Int>? = null
    private var loadedCriteria: DiscoveryCriteria? = null

    init {
        viewModelScope.launch { account.accountKey.distinctUntilChanged().collect(::onAccount) }
        viewModelScope.launch { favorites.ids.collect(::onFavoriteIds) }
        viewModelScope.launch { city.selected.collect(::onCity) }
        viewModelScope.launch { location.current.collect(::onLocation) }
        viewModelScope.launch {
            queries.debounce(QUERY_DEBOUNCE_MS).collect(::onDebouncedQuery)
        }
        loadCatalogs()
    }

    private fun onDebouncedQuery(text: String) {
        if (purpose != SearchPurpose.CheckInPicker) {
            if (searchText(text) != requestedText) loadShops(reset = true)
            return
        }
        if (!cityReady || searchText(text) != searchText(currentState.query)) return
        val alreadyRequested = searchText(text) == requestedText &&
            (loadJob?.isActive == true || loadedCriteria?.let(::matchesCurrentSearch) == true)
        if (!alreadyRequested) loadShops(reset = true)
    }

    override suspend fun handleActionInternal(action: SearchAction) {
        when (action) {
            SearchAction.ToggleNearby -> toggleNearby()
            SearchAction.LocationGranted -> locationGranted()
            SearchAction.LocationDenied -> locationDenied()
            SearchAction.LocationPermanentlyDenied -> locationPermanentlyDenied()
            SearchAction.DismissLocationFailure -> cancelNearbyRequest()
            is SearchAction.ToggleFavorite -> toggleFavorite(action.shopId)
            is SearchAction.DismissFavoriteFailure -> updateState {
                if (favoriteFailureId == action.id) copy(favoriteFailureId = null) else this
            }
            is SearchAction.OpenShop -> openShop(action.shopId)
            is SearchAction.SetKind, SearchAction.ToggleOpen, SearchAction.ToggleNew,
            SearchAction.ToggleVisited, SearchAction.ToggleFavorites, is SearchAction.SetWave,
            is SearchAction.SetMinRating, is SearchAction.ToggleCatalog -> handleFilterAction(action)
            else -> handleSearchAction(action)
        }
    }

    private suspend fun handleSearchAction(action: SearchAction) {
        when (action) {
            is SearchAction.Query -> setQuery(action.text)
            is SearchAction.PresentationChanged -> setSearchPresentation(action.active)
            SearchAction.ActivateSearch -> updateState { copy(searchActive = true) }
            SearchAction.CancelSearch -> cancelSearch()
            SearchAction.ToggleFilters -> toggleFilters()
            SearchAction.RetryCatalogs -> loadCatalogs()
            SearchAction.CloseFilters -> updateState { copy(showFilters = false) }
            is SearchAction.ApplyFilters -> applyFilters(action.filters)
            SearchAction.ClearFilters -> clearFilters()
            SearchAction.ResetFilterSelections -> clearFilters(clearQuery = false)
            SearchAction.LoadMore -> loadShops(reset = false)
            SearchAction.RetryLoadMore -> if (currentState.loadMoreError != null) loadShops(reset = false, retry = true)
            SearchAction.Refresh -> if (!currentState.isRefreshing && !currentState.isLoading) loadShops(reset = true)
            else -> error("Not a search action: $action")
        }
    }

    private suspend fun handleFilterAction(action: SearchAction) {
        when (action) {
            is SearchAction.SetKind -> changeFilters { copy(kind = action.kind) }
            SearchAction.ToggleOpen -> changeFilters { copy(openOnly = !openOnly) }
            SearchAction.ToggleNew -> changeFilters { copy(newOnly = !newOnly) }
            SearchAction.ToggleVisited -> if (guarded(DiscoveryGate.VisitedFilter)) changeFilters { copy(visitedOnly = !visitedOnly) }
            SearchAction.ToggleFavorites -> if (guarded(DiscoveryGate.FavoritesFilter)) changeFilters { copy(favoritesOnly = !favoritesOnly) }
            is SearchAction.SetWave -> changeFilters { copy(coffeeWave = action.level) }
            is SearchAction.SetMinRating -> changeFilters { copy(minRating = action.rating) }
            is SearchAction.ToggleCatalog -> toggleCatalog(action)
            else -> error("Not a filter action: $action")
        }
    }

    private fun toggleCatalog(action: SearchAction.ToggleCatalog) = changeFilters {
        when (action.kind) {
            CatalogKind.Roaster -> copy(roasterIds = roasterIds.toggle(action.id))
            CatalogKind.Bean -> copy(beanIds = beanIds.toggle(action.id))
            CatalogKind.Equipment -> copy(equipmentIds = equipmentIds.toggle(action.id))
            CatalogKind.BrewMethod -> copy(brewMethodIds = brewMethodIds.toggle(action.id))
            CatalogKind.Tag -> copy(tagIds = tagIds.toggle(action.id))
        }
    }

    private fun cancelSearch() {
        cancelNearbyRequest()
        if (currentState.activeFilterCount > 0) clearFilters() else setQuery("")
        updateState { copy(searchActive = false) }
    }

    private suspend fun openShop(shopId: String) {
        if (purpose == SearchPurpose.Discovery) analytics.shopOpened(currentState.visibleShops.indexOfFirst { it.id == shopId }.takeIf { it >= 0 }?.plus(1))
        sendEvent(SearchEvent.OpenShop(shopId))
    }

    private fun locationGranted() {
        location.refresh()
        if (!currentState.nearbyRequested) return
        locationTimeout?.cancel()
        locationTimeout = viewModelScope.launch {
            // The platform fix can take up to ~12s (two providers × 6s) when there is no cached
            // point; a 10s drop used to race it — the late fix arrived to a cancelled request.
            // onLocation cancels this timeout the moment the fix lands.
            delay(15_000)
            if (currentState.nearbyRequested) locationDenied()
        }
    }

    private fun locationDenied() {
        if (location.current.value != null) location.refresh()
        val requested = currentState.nearbyRequested
        reportLocation(GeolocationOutcome.Unavailable, requested)
        cancelNearbyRequest()
        if (requested) updateState { copy(locationUnavailable = true) }
    }

    /** The system will not prompt again; the notice's only way out is the app settings screen. */
    private fun locationPermanentlyDenied() {
        locationDenied()
        updateState { copy(locationSettingsNeeded = true) }
    }

    private fun cancelNearbyRequest() {
        locationTimeout?.cancel()
        updateState { copy(nearbyRequested = false, locationUnavailable = false, locationSettingsNeeded = false) }
    }

    // ---- what comes from outside ----

    private fun onAccount(key: String?) {
        val first = !accountSeen
        accountSeen = true
        updateState { copy(isGuest = key == null, showFilters = key != null && showFilters) }
        if (first) {
            loadPickerRecents(key)
            return
        }
        // Another account's visited and favorites are not this account's: the filters go, the page is read again.
        generation++
        loadJob?.cancel()
        favoriteIds = null
        lastSearchResult = null
        loadedCriteria = null
        updateState { copy(filters = filters.copy(visitedOnly = false, favoritesOnly = false), shops = emptyList(),
            favoriteUpdates = emptySet(), favoriteFailureId = null, pickerResultCriteria = null, pickerRecentShops = emptyList()) }
        loadPickerRecents(key)
        if (cityReady) loadShops(reset = true)
    }

    private fun loadPickerRecents(key: String?) {
        recentJob?.cancel()
        val source = recentShops?.takeIf { key != null }
        updateState { copy(pickerRecentsLoading = source != null) }
        if (source == null) return
        recentJob = viewModelScope.launch {
            val wait = launch {
                delay(PICKER_RECENTS_WAIT_MS)
                updateState { copy(pickerRecentsLoading = false) }
            }
            val result = source.load()
            wait.cancel()
            currentCoroutineContext().ensureActive()
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            if (account.currentAccountKey() == key) {
                updateState { copy(pickerRecentShops = result.getOrNull().orEmpty(), pickerRecentsLoading = false) }
            }
        }
    }

    private fun onFavoriteIds(ids: Set<String>) {
        val changed = favoriteIds != null && favoriteIds != ids
        favoriteIds = ids
        updateState { copy(shops = withFavoriteMembership(shops, ids)) }
        if (changed && currentState.filters.favoritesOnly && cityReady) loadShops(reset = true)
    }

    private fun onCity(selection: DiscoveryCitySelection?) {
        if (!cityReady || selection == null) return
        val beforeQuery = currentState.criteria.searchQuery()
        val before = currentState.filters
        if (selection.manual) cancelNearbyRequest()
        updateState { copy(filters = filters.copy(cityId = selection.id, nearbyOnly = filters.nearbyOnly && !selection.manual)) }
        if (selection.manual) trackChange(before)
        if (beforeQuery != currentState.criteria.searchQuery()) loadShops(reset = true)
    }

    private fun onLocation(point: Coordinates?) {
        if (point == null) return clearUserLocation()
        if (!point.isValid || (point == origin && !currentState.nearbyRequested)) return
        if (purpose == SearchPurpose.CheckInPicker) return onPickerLocation(point)
        val enabling = currentState.nearbyRequested
        val before = currentState.filters
        // Later fixes only move the point: availability is news once, or when the user asked for it.
        if (enabling || origin == null) reportLocation(GeolocationOutcome.Available, enabling)
        origin = point
        cancelNearbyRequest()
        updateState { copy(canUseNearby = true, userLocation = point,
            filters = filters.copy(nearbyOnly = enabling || filters.nearbyOnly)) }
        if (enabling) trackChange(before)
        if (currentState.filters.nearbyOnly) {
            updateState { copy(shops = emptyList()) }
            if (cityReady) loadShops(reset = true)
        }
    }

    /** The nearest shops come first as soon as the position is known; a few steps aside keep the list as it is. */
    private fun onPickerLocation(point: Coordinates) {
        val moved = distanceMeters(origin, point)
        cancelNearbyRequest()
        if (moved != null && moved < PICKER_MOVE_METERS) return
        origin = point
        updateState { copy(canUseNearby = true, userLocation = point) }
        if (cityReady) loadShops(reset = true)
    }

    private fun clearUserLocation() {
        if (origin == null && currentState.userLocation == null) return
        val wasMeasured = currentState.criteria.searchQuery().origin != null
        origin = null
        updateState { copy(canUseNearby = false, userLocation = null, filters = filters.copy(nearbyOnly = false)) }
        if (wasMeasured && cityReady) loadShops(reset = true)
    }

    private fun reportLocation(outcome: GeolocationOutcome, userTriggered: Boolean = false) {
        if (purpose == SearchPurpose.Discovery) analytics.geolocation(PLACEMENT, userTriggered = userTriggered, outcome = outcome)
    }

    private fun loadCatalogs() {
        if (catalogJob?.isActive == true) return
        updateState { copy(catalogLoadState = CatalogLoadState.Loading) }
        catalogJob = viewModelScope.launch {
            val initial = !cityReady
            val beforeCity = currentState.filters.cityId
            try {
                applyCatalogs(repository.catalogs().getOrThrow())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updateState { copy(catalogLoadState = CatalogLoadState.Failed) }
            }
            cityReady = true
            if (initial || beforeCity != currentState.filters.cityId) loadShops(reset = true)
        }
    }

    private suspend fun applyCatalogs(catalogs: com.coffeepeek.feature.discovery.domain.model.DiscoveryCatalogs) {
        val resolvedCityId = city.resolve(catalogs.cities)
        val cityId = city.selected.value?.id?.takeIf { id -> catalogs.cities.any { it.id == id } } ?: resolvedCityId
        updateState {
            copy(catalogs = catalogs, catalogLoadState = CatalogLoadState.Ready,
                filters = filters.copy(cityId = cityId))
        }
    }

    // ---- filters ----

    private suspend fun toggleFilters() {
        val opening = !currentState.showFilters
        if (opening && purpose == SearchPurpose.Discovery && !guarded(DiscoveryGate.AdvancedFilters)) return
        if (opening) analytics.filtersOpened()
        updateState { copy(showFilters = opening) }
        if (opening && currentState.catalogLoadState == CatalogLoadState.Failed) loadCatalogs()
    }

    private fun applyFilters(filters: DiscoveryFilters) {
        if (purpose == SearchPurpose.Discovery && account.currentAccountKey() == null) return
        val before = currentState.filters.analyticsValues()
        val after = filters.analyticsValues()
        analytics.filtersChanged(after.keys.sorted(), changedFilterKeys(before, after), FilterAction.Apply)
        updateState { copy(filters = filters, shops = if (this.filters.nearbyOnly != filters.nearbyOnly) emptyList() else shops) }
        loadShops(reset = true)
    }

    private fun changeFilters(transform: DiscoveryFilters.() -> DiscoveryFilters) {
        val before = currentState.filters
        updateState { copy(filters = filters.transform()) }
        trackChange(before)
        loadShops(reset = true)
    }

    private fun toggleNearby() {
        if (currentState.nearbyRequested) return
        if (!currentState.canUseNearby) {
            updateState { copy(nearbyRequested = true, locationUnavailable = false,
                locationPermissionRequest = locationPermissionRequest + 1) }
            return
        }
        cancelNearbyRequest()
        if (purpose == SearchPurpose.CheckInPicker) return location.refresh()
        val before = currentState.filters
        val enabling = !before.nearbyOnly
        updateState { copy(filters = filters.copy(nearbyOnly = enabling), shops = emptyList()) }
        trackChange(before)
        loadShops(reset = true)
        if (enabling) location.refresh()
    }

    private fun clearFilters(clearQuery: Boolean = true) {
        cancelNearbyRequest()
        val before = currentState.filters.analyticsValues()
        val after = currentState.filters.clearSelections().analyticsValues()
        analytics.filtersChanged(after.keys.sorted(), changedFilterKeys(before, after), FilterAction.Reset)
        if (clearQuery) queries.tryEmit("")
        updateState { copy(query = if (clearQuery) "" else query, filters = filters.clearSelections(), shops = if (filters.nearbyOnly) emptyList() else shops) }
        loadShops(reset = true)
    }

    private fun setQuery(text: String) {
        updateState { copy(query = text) }
        queries.tryEmit(text)
    }

    private fun trackChange(before: DiscoveryFilters) {
        val old = before.analyticsValues()
        val new = currentState.filters.analyticsValues()
        val changed = changedFilterKeys(old, new)
        if (changed.isNotEmpty()) analytics.filtersChanged(new.keys.sorted(), changed, FilterAction.Apply)
    }

    /** A guest cannot use this switch: the gate is reported and the sign-in screen asked for. */
    private suspend fun guarded(gate: DiscoveryGate): Boolean {
        if (account.currentAccountKey() != null) return true
        analytics.gateShown(gate)
        sendEvent(SearchEvent.SignInRequired)
        return false
    }

    // ---- the list ----

    private fun loadShops(reset: Boolean, retry: Boolean = false) {
        val snapshot = currentState
        if (!reset && (!snapshot.copy(loadMoreError = if (retry) null else snapshot.loadMoreError).canLoadMore ||
                loadedCriteria?.let(::matchesCurrentSearch) != true)) return
        loadJob?.cancel()
        beginLoading(reset)
        val mine = generation
        loadJob = viewModelScope.launch { performSearch(reset, mine) }
    }

    private suspend fun performSearch(reset: Boolean, generation: Long) {
        val page = if (reset) 1 else currentState.currentPage + 1
        val criteria = currentState.criteria
        if (reset) rankingPoint = origin
        val query = criteria.searchQuery(page, PAGE_SIZE).copy(rankFrom = rankingPoint)
        val presentation = presentationVersion
        if (reset) lastSearchResult = null
        val key = account.currentAccountKey()
        val run = if (reset) startSearch() else null
        val result = repository.search(query)
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        currentCoroutineContext().ensureActive()
        if (generation != this.generation || key != account.currentAccountKey()) return
        if (purpose == SearchPurpose.CheckInPicker && !matchesCurrentSearch(criteria)) {
            updateState { copy(isLoading = false, isRefreshing = false, isLoadingMore = false) }
            return
        }
        val visibleRun = if (reset) visibleSearchRun(run, presentation, criteria) else null
        finishSearch(result, criteria, reset, visibleRun)
    }

    private fun finishSearch(result: Result<Paged<ShopSummary>>, criteria: DiscoveryCriteria, reset: Boolean, run: SearchRun?) {
        result.onSuccess {
            loadedCriteria = criteria
            if (reset) lastSearchResult = criteria to it.totalCount
            applyPage(it, criteria, reset, run)
        }.onFailure { failure ->
            if (failure is CancellationException) throw failure
            run?.failed(failure)
            val failureMessage = SearchError((failure as? DiscoveryFailure)?.serverMessage)
            updateState { copy(isLoading = false, isRefreshing = false, isLoadingMore = false,
                error = failureMessage.takeIf { reset }, loadMoreError = failureMessage.takeUnless { reset }) }
        }
    }

    private fun beginLoading(reset: Boolean) = updateState {
        when {
            reset && shops.isEmpty() -> copy(isLoading = true, isRefreshing = false, isLoadingMore = false, error = null, loadMoreError = null)
            reset -> copy(isRefreshing = true, isLoading = false, isLoadingMore = false, error = null, loadMoreError = null)
            else -> copy(isLoadingMore = true, error = null, loadMoreError = null)
        }
    }

    private fun setSearchPresentation(active: Boolean) {
        if (searchPresented == active) return
        searchPresented = active
        presentationVersion++
        if (active) lastSearchResult?.takeIf { matchesCurrentSearch(it.first) }?.let { startSearch()?.results(it.second) }
    }

    private fun visibleSearchRun(run: SearchRun?, version: Long, criteria: DiscoveryCriteria): SearchRun? {
        if (!searchPresented || !matchesCurrentSearch(criteria)) return null
        return if (run == null) startSearch() else run.takeIf { version == presentationVersion }
    }

    private fun matchesCurrentSearch(criteria: DiscoveryCriteria): Boolean =
        criteria.matchesPickerQuery(currentState.criteria)

    private fun startSearch(): SearchRun? {
        val state = currentState
        requestedText = searchText(state.query)
        if (!searchPresented) return null
        return analytics.searchStarted(state.query.trim(), state.filters.analyticsValues().keys.toList(),
            state.criteria.searchQuery().origin != null, citySlug = state.filters.cityId, criteria = state.query.normalizedQuery() to state.filters)
    }

    private fun applyPage(result: Paged<ShopSummary>, criteria: DiscoveryCriteria, reset: Boolean, run: SearchRun?) {
        run?.results(result.totalCount)
        updateState {
            val loaded = if (reset) result.items else shops + result.items
            copy(shops = favoriteIds?.let { withFavoriteMembership(loaded, it) } ?: loaded,
                currentPage = result.currentPage, totalPages = result.totalPages, hasMore = result.hasMore,
                isLoading = false, isRefreshing = false, isLoadingMore = false, error = null, loadMoreError = null,
                pickerResultCriteria = criteria.takeIf { purpose == SearchPurpose.CheckInPicker })
        }
    }

    // ---- favorites ----

    private suspend fun toggleFavorite(shopId: String) {
        val shop = currentState.shops.firstOrNull { it.id == shopId } ?: return
        if (favorites.selectCollections(shop.id)) return
        if (currentState.isGuest) { sendEvent(SearchEvent.SignInRequired); return }
        val started = favoriteGuard.withLock {
            if (shopId in currentState.favoriteUpdates) false else { updateState { copy(favoriteUpdates = favoriteUpdates + shopId, favoriteFailureId = null) }; true }
        }
        if (!started) return
        val generation = this.generation
        val previous = shop.isFavorite
        val next = !previous
        updateState { copy(shops = shops.map { if (it.id == shopId) it.copy(isFavorite = next) else it }) }
        writeFavorite(shop, next, previous, generation)
    }

    private suspend fun writeFavorite(shop: ShopSummary, next: Boolean, previous: Boolean, generation: Long) {
        try {
            favorites.setFavorite(shop, next).getOrThrow()
            currentCoroutineContext().ensureActive()
        } catch (cancelled: CancellationException) {
            restoreFavorite(shop.id, previous, generation)
            throw cancelled
        } catch (error: Exception) {
            favoriteFailed(shop.id, previous, generation)
        } finally {
            favoriteGuard.withLock { if (generation == this.generation) updateState { copy(favoriteUpdates = favoriteUpdates - shop.id) } }
        }
    }

    private fun favoriteFailed(shopId: String, previous: Boolean, generation: Long) {
        if (generation != this.generation) return
        restoreFavorite(shopId, previous, generation)
        val failureId = ++favoriteFailureSequence
        updateState { copy(favoriteFailureId = failureId) }
    }

    /** Back to what it was, unless the favorites of the account already say otherwise: they win. */
    private fun restoreFavorite(shopId: String, previous: Boolean, generation: Long) {
        if (generation != this.generation) return
        val observed = favoriteIds?.contains(shopId)
        updateState { copy(shops = shops.map { if (it.id == shopId) it.copy(isFavorite = observed ?: previous) else it }) }
    }
}

private fun Set<String>.toggle(id: String): Set<String> = if (id in this) this - id else this + id

private fun String.normalizedQuery(): String = trim().replace(Regex("\\s+"), " ")
