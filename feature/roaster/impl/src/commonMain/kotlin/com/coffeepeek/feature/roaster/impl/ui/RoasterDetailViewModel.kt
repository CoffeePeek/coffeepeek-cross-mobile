package com.coffeepeek.feature.roaster.impl.ui

import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.roaster.api.RoasterContentAction
import com.coffeepeek.feature.roaster.api.RoasterDetailAnalytics
import com.coffeepeek.feature.roaster.api.RoasterDetailSection
import com.coffeepeek.feature.roaster.api.RoasterFavoriteTarget
import com.coffeepeek.feature.roaster.api.RoasterFavoritesPort
import com.coffeepeek.feature.roaster.api.RoasterShopPhotos
import com.coffeepeek.feature.roaster.domain.model.RoasterCoffeeShelf
import com.coffeepeek.feature.roaster.domain.model.RoasterDetails
import com.coffeepeek.feature.roaster.domain.repository.RoasterCoffeeShelfChangedException
import com.coffeepeek.feature.roaster.domain.repository.RoasterRepository
import com.coffeepeek.feature.roaster.impl.ui.data.normalizeExternalUrl
import com.coffeepeek.feature.roaster.impl.ui.data.normalizeInstagramUrl
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterDetailAction
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterDetailEvent
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterDetailState
import com.coffeepeek.feature.roaster.impl.ui.model.RoasterMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

internal class RoasterDetailViewModel(
    private val slug: String,
    private val repository: RoasterRepository,
    private val favorites: RoasterFavoritesPort = RoasterFavoritesPort.None,
    private val shopPhotos: RoasterShopPhotos = RoasterShopPhotos.None,
    private val analytics: RoasterDetailAnalytics = RoasterDetailAnalytics.None,
) : MviViewModel<RoasterDetailState, RoasterDetailAction, RoasterDetailEvent>(RoasterDetailState()) {
    private var initialized = false
    private var loadJob: Job? = null
    private var loadRevision = 0L
    private var shelfJob: Job? = null

    init { onAction(RoasterDetailAction.Initialize) }

    override suspend fun handleActionInternal(action: RoasterDetailAction) {
        when (action) {
            RoasterDetailAction.Initialize -> initialize()
            RoasterDetailAction.Retry -> load()
            RoasterDetailAction.Back -> sendEvent(RoasterDetailEvent.Back)
            RoasterDetailAction.ToggleFavorite -> toggleFavorite()
            is RoasterDetailAction.SelectTab -> updateState { copy(selectedTab = action.tab) }
            is RoasterDetailAction.OpenPhoto -> openPhoto(action.url)
            RoasterDetailAction.ClosePhoto -> updateState { copy(previewPhotoUrl = null) }
            is RoasterDetailAction.OpenShop -> openShop(action.slug)
            RoasterDetailAction.OpenInstagram -> currentState.details?.contact?.instagramLink?.let {
                openLink(RoasterContentAction.Instagram, normalizeInstagramUrl(it))
            }
            RoasterDetailAction.OpenWebsite -> currentState.details?.contact?.siteLink?.let {
                openLink(RoasterContentAction.Website, normalizeExternalUrl(it))
            }
            RoasterDetailAction.DismissMessage -> updateState { copy(message = null) }
            RoasterDetailAction.LoadMoreCoffees -> loadMoreCoffees()
            is RoasterDetailAction.OpenCoffee -> openCoffee(action.slug)
        }
    }

    private suspend fun initialize() {
        if (initialized) return
        initialized = true
        coroutineScope {
            launch { observeFavoriteKeys() }
            launch { observeFavoriteErrors() }
            launch { load() }
        }
    }

    private fun openPhoto(url: String) {
        if (currentState.details?.photos?.any { it.url == url } != true) return
        analytics.contentInteracted(RoasterDetailSection.Photos, RoasterContentAction.Open)
        updateState { copy(previewPhotoUrl = url) }
    }

    private suspend fun openShop(slug: String) {
        if (currentState.details?.shops?.any { it.slug == slug } != true) return
        analytics.contentInteracted(RoasterDetailSection.Shops, RoasterContentAction.Select)
        analytics.shopOpened()
        sendEvent(RoasterDetailEvent.OpenShop(slug))
    }

    private suspend fun openLink(action: RoasterContentAction, url: String) {
        analytics.contentInteracted(RoasterDetailSection.Contacts, action)
        sendEvent(RoasterDetailEvent.OpenLink(url))
    }

    // Only loaded bags open; the blurred preview row is behind the "show all" button.
    private suspend fun openCoffee(slug: String) {
        if (currentState.details?.coffeeShelf?.items?.any { it.slug == slug } == true) sendEvent(RoasterDetailEvent.OpenCoffee(slug))
    }

    private suspend fun observeFavoriteKeys() {
        try {
            favorites.observeKeys().collect { result ->
                result.onSuccess { keys -> updateState { copy(favoriteKeys = keys) } }
                    .onFailure {
                        if (it is CancellationException) throw it
                        updateState { copy(message = RoasterMessage.FavoritesUnavailable) }
                    }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { updateState { copy(message = RoasterMessage.FavoritesUnavailable) } }
    }

    private suspend fun observeFavoriteErrors() {
        try {
            favorites.observeErrors().collect { error -> if (error != null) updateState { copy(message = RoasterMessage.FromStore(error)) } }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Error reporting is best effort. */ }
    }

    private fun toggleFavorite() {
        val state = currentState
        val details = state.details ?: return
        val key = details.address.slug.ifBlank { details.id }
        val target = RoasterFavoriteTarget(key, details.name, details.photos.firstOrNull()?.url,
            details.address.canonicalPath, details.address.revision, details.address.isAlias)
        favorites.change(target, favorite = !state.isFavorite) {
            updateState { copy(message = RoasterMessage.FavoriteChangeFailed) }
        }
    }

    private suspend fun load() {
        loadJob?.cancel()
        val job = currentCoroutineContext().job
        val revision = ++loadRevision
        loadJob = job
        updateState { copy(isLoading = true, loadFailed = false) }
        try {
            if (slug.isBlank() || slug.length > MAX_SLUG) {
                updateState { copy(loadFailed = true) }
                return
            }
            val details = repository.getRoaster(slug).getOrThrow()
            currentCoroutineContext().ensureActive()
            if (loadJob !== job || revision != loadRevision) return
            // A refresh replaces the shelf with its first page; a next-page request for the old one is void.
            shelfJob?.cancel()
            updateState { copy(isLoading = false, details = details, isLoadingMoreCoffees = false, loadMoreCoffeesFailed = false) }
            enrichShopPhotos(details, job, revision)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            if (loadJob === job && revision == loadRevision && job.isActive) updateState { copy(loadFailed = true) }
        } finally {
            if (loadJob === job) { loadJob = null; updateState { copy(isLoading = false) } }
        }
    }

    private suspend fun enrichShopPhotos(details: RoasterDetails, job: Job, revision: Long) {
        val shops = coroutineScope {
            details.shops.map { shop ->
                async { if (!shop.photoUrl.isNullOrBlank()) shop else shop.copy(photoUrl = shopPhotos.firstPhoto(shop.slug)) }
            }.awaitAll()
        }
        currentCoroutineContext().ensureActive()
        if (loadJob !== job || revision != loadRevision) return
        updateState { if (this.details?.id == details.id) copy(details = this.details.copy(shops = shops)) else this }
    }

    // One request at a time; the result applies only to the shelf it was requested for and keeps it on failure.
    private suspend fun loadMoreCoffees() {
        val shelf = currentState.details?.coffeeShelf ?: return
        if (!shelf.hasMore || shelfJob?.isActive == true) return
        val job = currentCoroutineContext().job
        shelfJob = job
        updateState { copy(isLoadingMoreCoffees = true, loadMoreCoffeesFailed = false) }
        val next = nextShelf(shelf)
        next.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        currentCoroutineContext().ensureActive()
        if (shelfJob !== job || currentState.details?.coffeeShelf !== shelf) return
        shelfJob = null
        updateState {
            val current = details ?: return@updateState this
            copy(details = next.fold({ current.copy(coffeeShelf = it) }, { current }),
                isLoadingMoreCoffees = false, loadMoreCoffeesFailed = next.isFailure)
        }
    }

    private suspend fun nextShelf(shelf: RoasterCoffeeShelf): Result<RoasterCoffeeShelf?> {
        val page = repository.getRoasterCoffeeShelfPage(slug, shelf.nextOffset, COFFEE_PAGE_SIZE, shelf.shelfVersion)
        // The shelf changed on the server: the loaded bags are replaced by a fresh first page.
        if (page.exceptionOrNull() is RoasterCoffeeShelfChangedException) return repository.getRoaster(slug).map { it.coffeeShelf }
        return page.map(shelf::append)
    }

    override fun onCleared() {
        loadRevision++
        loadJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val MAX_SLUG = 200
        const val COFFEE_PAGE_SIZE = 18
    }
}

/** The page carries the server's count, version, preview and next offset; bags already shown are not repeated. */
internal fun RoasterCoffeeShelf.append(page: RoasterCoffeeShelf): RoasterCoffeeShelf {
    val known = items.mapTo(HashSet()) { it.id }
    return page.copy(items = items + page.items.filter { known.add(it.id) })
}
