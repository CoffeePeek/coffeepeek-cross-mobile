package com.coffeepeek.feature.discovery.impl.editorial

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.discovery.api.*
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class EditorialViewModel(
    private val repository: EditorialCollectionsRepository,
    private val favorites: DiscoveryFavorites,
    private val account: DiscoveryAccount,
    placement: EditorialPlacement,
    private val slug: String? = null,
    private val analytics: EditorialCollectionsAnalytics = NoEditorialCollectionsAnalytics,
    private val cities: suspend () -> Result<List<CityEntry>> = { Result.success(emptyList()) },
    initialCitySlug: String? = null,
) : MviViewModel<EditorialState, EditorialAction, EditorialEvent>(EditorialState(placement, citySlug = initialCitySlug)) {
    private var generation = 0L
    private var load: Job? = null
    private var identity = account.currentAccountKey()
    private var accountGeneration = 0L
    private var favoriteObserver: Job? = null
    private val favoriteJobs = mutableMapOf<String, Job>()

    init { observePersonalState() }

    override suspend fun handleActionInternal(action: EditorialAction) {
        when (action) {
            is EditorialAction.Context -> context(action)
            EditorialAction.Refresh -> if (currentState.active) loadFirst()
            EditorialAction.LoadMore -> loadMore()
            is EditorialAction.GlobalOnly -> changeGlobal(action.enabled)
            is EditorialAction.SelectCity -> selectCity(action.slug)
            is EditorialAction.OpenCollection -> openCollection(action.slug)
            EditorialAction.OpenCatalog -> openCatalog()
            is EditorialAction.OpenShop -> openShop(action.slug)
            is EditorialAction.Favorite -> favorite(action.slug)
            EditorialAction.Share -> share()
            EditorialAction.DismissFavoriteFailure -> updateState { copy(favoriteFailure = null) }
        }
    }

    private fun context(action: EditorialAction.Context) {
        val locale = if (action.locale.startsWith("be")) "be" else "ru"
        val changed = currentState.citySlug != action.citySlug || currentState.locale != locale
        val activate = action.active && !currentState.active
        if (!action.active || changed) cancelLoad()
        updateState {
            copy(citySlug = action.citySlug, locale = locale, active = action.active,
                collections = if (changed) emptyList() else collections,
                detail = if (changed) null else detail, nextCursor = if (changed) null else nextCursor)
        }
        if (action.active && (changed || activate)) loadFirst()
        if (action.active && currentState.placement == EditorialPlacement.Catalog && currentState.cities.isEmpty()) loadCities()
    }

    private fun loadCities() {
        viewModelScope.launch {
            val result = cities()
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            result.onSuccess { options -> updateState { copy(cities = options) } }
        }
    }

    private fun cancelLoad() {
        generation++
        load?.cancel()
        load = null
        updateState { copy(isLoading = false, isRefreshing = false, loadingMore = false) }
    }

    private fun loadFirst() {
        cancelLoad()
        val ticket = generation
        val before = currentState
        updateState { copy(isLoading = collections.isEmpty() && detail == null, isRefreshing = true,
            failed = false, loadMoreFailed = false, unavailable = false, nextCursor = null) }
        load = viewModelScope.launch {
            if (before.placement == EditorialPlacement.Detail) loadDetail(ticket, before)
            else loadCollections(ticket, before)
        }
    }

    private suspend fun loadCollections(ticket: Long, before: EditorialState) {
        val result = repository.collections(before.citySlug.takeUnless { before.onlyGlobal }, before.locale,
            limit = if (before.placement == EditorialPlacement.Feed) 2 else 20)
        if (!accept(ticket)) return
        result.fold(onSuccess = { page ->
            updateState { copy(collections = page.items, nextCursor = page.nextCursor, isLoading = false, isRefreshing = false) }
        }, onFailure = { failure(it, false) })
    }

    private suspend fun loadDetail(ticket: Long, before: EditorialState) {
        val result = repository.detail(slug.orEmpty(), before.locale)
        if (!accept(ticket)) return
        result.fold(onSuccess = { value ->
            updateState { copy(detail = value, nextCursor = value.nextCursor, isLoading = false, isRefreshing = false) }
        }, onFailure = { failure(it, false) })
    }

    private fun loadMore() {
        val before = currentState
        val cursor = before.nextCursor ?: return
        if (!before.active || before.isRefreshing || before.loadingMore || before.placement == EditorialPlacement.Feed) return
        val ticket = generation
        updateState { copy(loadingMore = true, loadMoreFailed = false) }
        load = viewModelScope.launch {
            if (before.placement == EditorialPlacement.Detail) morePlaces(ticket, before, cursor)
            else moreCollections(ticket, before, cursor)
        }
    }

    private suspend fun moreCollections(ticket: Long, before: EditorialState, cursor: String) {
        val result = repository.collections(before.citySlug.takeUnless { before.onlyGlobal }, before.locale, cursor, 20)
        if (!accept(ticket)) return
        result.fold(onSuccess = { page ->
            updateState { copy(collections = (collections + page.items).distinctBy { it.slug }, nextCursor = page.nextCursor, loadingMore = false) }
        }, onFailure = { failure(it, true) })
    }

    private suspend fun morePlaces(ticket: Long, before: EditorialState, cursor: String) {
        val result = repository.items(slug.orEmpty(), before.locale, cursor)
        if (!accept(ticket)) return
        result.fold(onSuccess = { page ->
            updateState { copy(detail = detail?.copy(items = (detail!!.items + page.items).distinctBy { it.shop.id }),
                nextCursor = page.nextCursor, loadingMore = false) }
        }, onFailure = { failure(it, true) })
    }

    private fun failure(error: Throwable, pagination: Boolean) {
        if (error is CancellationException) throw error
        val kind = (error as? EditorialCollectionFailure)?.kind
        if (pagination && kind == EditorialCollectionFailureKind.InvalidCursor) {
            reloadPublishedRevision()
            return
        }
        val unavailable = kind == EditorialCollectionFailureKind.Unavailable
        updateState { copy(isLoading = false, isRefreshing = false, loadingMore = false,
            failed = !pagination && !unavailable, loadMoreFailed = pagination && !unavailable,
            unavailable = unavailable, detail = if (unavailable || !pagination) null else detail,
            collections = if (pagination && !unavailable) collections else emptyList(),
            nextCursor = if (unavailable) null else nextCursor) }
    }

    private fun changeGlobal(enabled: Boolean) {
        if (currentState.onlyGlobal == enabled) return
        updateState { copy(onlyGlobal = enabled, collections = emptyList(), nextCursor = null) }
        if (currentState.active) loadFirst()
    }

    private fun selectCity(citySlug: String?) {
        if (citySlug != null && currentState.cities.none { it.id == citySlug }) return
        context(EditorialAction.Context(citySlug, currentState.locale, currentState.active))
    }

    private fun observePersonalState() {
        if (currentState.placement != EditorialPlacement.Detail) return
        observeFavorites(identity)
        viewModelScope.launch { account.accountKey.collect { key -> if (key != identity) accountChanged(key) } }
    }

    private fun reloadPublishedRevision() {
        updateState { copy(detail = null, collections = emptyList(), nextCursor = null) }
        loadFirst()
    }

    private fun observeFavorites(owner: String?) {
        favoriteObserver?.cancel()
        if (owner == null) return
        val ticket = accountGeneration
        favoriteObserver = viewModelScope.launch {
            favorites.ids.collect { ids ->
                if (ticket == accountGeneration && owner == identity && account.currentAccountKey() == owner) {
                    updateState { copy(favoriteIds = ids) }
                }
            }
        }
    }

    private fun accountChanged(key: String?) {
        identity = key
        accountGeneration++
        favoriteJobs.values.forEach { it.cancel() }
        favoriteJobs.clear()
        updateState { copy(favoriteIds = emptySet(), favoritePending = emptySet(), favoriteFailure = null) }
        observeFavorites(key)
    }

    private fun favorite(id: String) {
        val shop = readyPlace(id)?.shop ?: return
        if (id in currentState.favoritePending || favorites.selectCollections(id)) return
        if (account.currentAccountKey() == null) { emit(EditorialEvent.SignIn); return }
        val owner = account.currentAccountKey()
        if (owner != identity) accountChanged(owner)
        val desired = id !in currentState.favoriteIds
        updateState { copy(favoritePending = favoritePending + id, favoriteFailure = null) }
        val ticket = accountGeneration
        favoriteJobs[id] = viewModelScope.launch { writeFavorite(id, shop, desired, owner, ticket) }
    }

    private suspend fun writeFavorite(id: String, shop: ShopSummary, desired: Boolean, owner: String?, ticket: Long) {
        val result = favorites.setFavorite(shop, desired)
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (ticket != accountGeneration || owner != identity || account.currentAccountKey() != owner) return
        finishFavorite(id, result, desired)
        favoriteJobs.remove(id)
    }

    private fun finishFavorite(id: String, result: Result<Unit>, desired: Boolean) {
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        updateState { copy(favoritePending = favoritePending - id, favoriteFailure = if (result.isFailure) id else null,
            favoriteIds = if (result.isSuccess) if (desired) favoriteIds + id else favoriteIds - id else favoriteIds) }
    }

    private fun openCollection(id: String) {
        if (!ready()) return
        val index = currentState.collections.indexOfFirst { it.slug == id }
        if (index < 0) return
        val item = currentState.collections[index]
        analytics.collectionOpened(id, item.publishedRevisionId, currentState.placement.name.lowercase(), index + 1)
        emit(EditorialEvent.OpenCollection(id))
    }

    private fun openCatalog() {
        if (!currentState.active) return
        analytics.catalogOpened(currentState.citySlug)
        emit(EditorialEvent.OpenCatalog(currentState.citySlug))
    }

    private fun openShop(id: String) {
        readyPlace(id) ?: return
        val detail = currentState.detail ?: return
        analytics.shopOpened(detail.summary.slug, detail.summary.publishedRevisionId, id, detail.items.indexOfFirst { it.shop.id == id } + 1)
        emit(EditorialEvent.OpenShop(id))
    }

    private fun share() {
        if (!ready()) return
        val summary = currentState.detail?.summary ?: return
        analytics.shared(summary.slug, summary.publishedRevisionId)
        emit(EditorialEvent.Share(summary.canonicalPath))
    }

    private fun readyPlace(id: String): EditorialCollectionPlace? =
        currentState.places.firstOrNull { it.shop.id == id }.takeIf { ready() }
    private fun ready(): Boolean = currentState.active && !currentState.isRefreshing && !currentState.failed && !currentState.unavailable
    private fun accept(ticket: Long): Boolean = ticket == generation && currentState.active
    private fun emit(event: EditorialEvent) { viewModelScope.launch { sendEvent(event) } }
}
