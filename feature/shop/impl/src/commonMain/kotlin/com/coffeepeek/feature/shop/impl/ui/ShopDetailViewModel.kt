package com.coffeepeek.feature.shop.impl.ui

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import androidx.lifecycle.viewModelScope
import com.coffeepeek.feature.shop.api.ShopDetailContext
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.shop.impl.ui.data.blockableAuthor
import com.coffeepeek.feature.shop.domain.model.ShopViewer
import com.coffeepeek.feature.shop.domain.model.ShopCheckIn
import com.coffeepeek.feature.shop.domain.model.ShopHelpfulVote
import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInVoteRepository
import com.coffeepeek.feature.shop.domain.repository.ShopFavorites
import com.coffeepeek.feature.shop.domain.repository.ShopWantToTry
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailAction
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailEvent
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailEventEnvelope
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailState
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopPriceLevel
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopWave
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

internal class ShopDetailViewModel(
    private val shopId: String,
    private val detailsRepository: ShopDetailsRepository,
    private val checkInVoteRepository: ShopCheckInVoteRepository,
    private val favoritesRepository: ShopFavorites,
    private val wantToTry: ShopWantToTry,
    private val currentViewer: suspend () -> Result<ShopViewer>,
    private val currentDayOfWeek: () -> Int,
    private val currentMinuteOfDay: () -> Int? = { null },
    initialSessionGeneration: Int = 0,
    initialRefreshGeneration: Long = 0,
    private val selectCollectionsOnFavorite: Boolean = false,
    /** A quick return (share, maps, phone) keeps the loaded page; only a long absence reloads it. */
    private val resumeRefreshAfter: Duration = 2.minutes,
) : MviViewModel<ShopDetailState, ShopDetailAction, ShopDetailEventEnvelope>(
    ShopDetailState(sessionGeneration = initialSessionGeneration, selectCollectionsOnFavorite = selectCollectionsOnFavorite),
) {
    private var shelfJob: Job? = null
    private var similarJob: Job? = null
    private var loadJob: Job? = null
    private var voteJob: Job? = null
    private var refreshQueued = false
    private var sessionGeneration = initialSessionGeneration
    private var refreshGeneration = initialRefreshGeneration
    private var resumedOnce = false
    private var loadedAt: TimeMark? = null
    private var favoriteMutationJob: Job? = null
    private var favoriteObservation: Job? = null
    private var wantToTryObservation: Job? = null
    private var favoriteGeneration = 0
    private var latestFavorites: Set<String>? = null

    init { onAction(ShopDetailAction.Retry) }

    override suspend fun handleActionInternal(action: ShopDetailAction) {
        when (action) {
            ShopDetailAction.Retry -> {
                observeSavedLists()
                load()
            }
            ShopDetailAction.Resume -> {
                updateClock()
                if (!resumedOnce) resumedOnce = true
                else if (loadedAt?.let { it.elapsedNow() >= resumeRefreshAfter } != false) load()
            }
            is ShopDetailAction.Refresh -> {
                if (action.generation <= refreshGeneration) return
                refreshGeneration = action.generation
                if (loadJob != null || voteJob != null) refreshQueued = true else load()
            }
            is ShopDetailAction.SessionChanged -> {
                if (action.generation <= sessionGeneration) return
                resetSession(action.generation)
                observeSavedLists()
                load()
            }
            ShopDetailAction.Back -> emitEvent(ShopDetailEvent.Back)
            ShopDetailAction.ReportShop -> {
                val context = detailContext() ?: return
                if (currentState.isLoggedIn) {
                    emitEvent(ShopDetailEvent.ReportShop(context))
                } else emitEvent(ShopDetailEvent.SignIn)
            }
            ShopDetailAction.OpenPriceInfo -> {
                if (ShopPriceLevel.from(currentState.details?.overview?.priceRange) != null) {
                    updateState { copy(priceInfoVisible = true) }
                }
            }
            ShopDetailAction.DismissPriceInfo -> updateState { copy(priceInfoVisible = false) }
            ShopDetailAction.OpenWaveInfo -> {
                if (ShopWave.from(currentState.details?.overview?.coffeeWave) != null) {
                    updateState { copy(waveInfoVisible = true) }
                }
            }
            ShopDetailAction.DismissWaveInfo -> updateState { copy(waveInfoVisible = false) }
            ShopDetailAction.OpenMap -> {
                val overview = currentState.details?.overview ?: return
                val latitude = overview.latitude ?: return
                val longitude = overview.longitude ?: return
                emitEvent(ShopDetailEvent.OpenMap(latitude, longitude, overview.title))
            }
            ShopDetailAction.OpenMenuGallery -> {
                if (currentState.details?.menu?.photos?.isNotEmpty() == true) {
                    emitEvent(ShopDetailEvent.OpenMenuGallery(shopId))
                }
            }
            ShopDetailAction.ToggleSchedule -> {
                updateClock()
                updateState { copy(scheduleExpanded = !scheduleExpanded) }
            }
            ShopDetailAction.ToggleFeatures -> updateState { copy(featuresExpanded = !featuresExpanded) }
            ShopDetailAction.SignIn -> emitEvent(ShopDetailEvent.SignIn)
            ShopDetailAction.Register -> emitEvent(ShopDetailEvent.Register)
            ShopDetailAction.ToggleFavorite -> toggleFavorite()
            ShopDetailAction.ToggleWantToTry -> toggleWantToTry()
            ShopDetailAction.Share -> {
                val overview = currentState.details?.overview ?: return
                val path = overview.canonicalPath?.takeIf { it.startsWith('/') && !it.startsWith("//") } ?: return
                emitEvent(ShopDetailEvent.ShareShop(path, overview.title))
            }
            ShopDetailAction.SuggestChange -> {
                val context = detailContext() ?: return
                if (currentState.isLoggedIn) emitEvent(ShopDetailEvent.SuggestChange(context))
                else emitEvent(ShopDetailEvent.SignIn)
            }
            ShopDetailAction.OpenRoute -> {
                val overview = currentState.details?.overview ?: return
                val latitude = overview.latitude ?: return
                val longitude = overview.longitude ?: return
                emitEvent(ShopDetailEvent.OpenRoute(latitude, longitude))
            }
            ShopDetailAction.OpenCheckIn -> {
                if (!currentState.isLoggedIn) emitEvent(ShopDetailEvent.SignIn)
                else detailContext()?.let { emitEvent(ShopDetailEvent.CreateCheckIn(it)) }
            }
            ShopDetailAction.OpenCheckIns -> currentState.details?.let {
                emitEvent(ShopDetailEvent.OpenCheckIns(shopId))
            }
            is ShopDetailAction.VoteCheckInHelpful -> voteCheckIn(action.checkInId)
            is ShopDetailAction.OpenAuthor -> {
                val row = visibleCheckIn(action.checkInId) ?: return
                val slug = row.authorSlug?.takeIf(String::isNotBlank) ?: return
                emitEvent(ShopDetailEvent.OpenAuthor(slug, row.username, row.authorAvatarUrl))
            }
            is ShopDetailAction.ReportCheckIn -> {
                val checkIn = currentState.details?.checkIns?.firstOrNull { it.id == action.checkInId } ?: return
                if (!currentState.isLoggedIn) emitEvent(ShopDetailEvent.SignIn)
                else if (!ownsCheckIn(checkIn)) emitEvent(ShopDetailEvent.ReportCheckIn(checkIn.id))
            }
            is ShopDetailAction.BlockAuthor -> {
                if (currentState.isLoading) return
                val row = visibleCheckIn(action.checkInId) ?: return
                val author = row.blockableAuthor(ownsCheckIn(row), currentState.isLoggedIn,
                    currentState.currentUserId) ?: return
                emitEvent(ShopDetailEvent.BlockAuthor(author))
            }
            is ShopDetailAction.OpenPhoto -> {
                if (action.index in action.urls.indices) {
                    emitEvent(ShopDetailEvent.OpenPhoto(action.urls, action.index, action.originals))
                }
            }
            is ShopDetailAction.OpenCheckInPhoto -> {
                val row = visibleCheckIn(action.checkInId) ?: return
                if (action.index in row.photoUrls.indices) {
                    emitEvent(ShopDetailEvent.OpenPhoto(row.photoDetailUrls, action.index, row.photoUrls))
                }
            }
            is ShopDetailAction.OpenCoffee, is ShopDetailAction.OpenRoaster,
            is ShopDetailAction.OpenSimilarShop -> openRelated(action)
            is ShopDetailAction.OpenLink -> {
                if (action.target.startsWith("https://") || action.target.startsWith("http://") ||
                    action.target.startsWith("mailto:") || action.target.startsWith("tel:")) {
                    emitEvent(ShopDetailEvent.OpenLink(action.target))
                }
            }
            is ShopDetailAction.CopyPhone -> {
                if (action.number == currentState.details?.contact?.phone?.trim()) {
                    emitEvent(ShopDetailEvent.CopyPhone(action.number))
                }
            }
        }
    }

    private fun resetSession(generation: Int) {
        sessionGeneration = generation
        cancelLoads()
        voteJob?.cancel()
        favoriteMutationJob?.cancel()
        loadJob = null
        voteJob = null
        favoriteMutationJob = null
        latestFavorites = null
        refreshQueued = false
        updateState { ShopDetailState(sessionGeneration = generation, selectCollectionsOnFavorite = selectCollectionsOnFavorite) }
    }

    private suspend fun load() {
        // A details response must not roll back a vote that completed after its request began.
        if (voteJob != null) { refreshQueued = true; return }
        if (loadJob != null) return
        val job = currentCoroutineContext().job
        val generation = sessionGeneration
        loadJob = job
        var wasCancelled = false
        beginLoading()
        try {
            val (viewer, loadedDetails) = coroutineScope {
                val details = async { detailsRepository.getDetails(shopId) }
                currentViewer().getOrThrow() to details.await().getOrThrow()
            }
            val details = if (viewer.isLoggedIn) loadedDetails
                else loadedDetails.copy(userCheckIns = emptyList())
            if (loadJob !== job || generation != sessionGeneration) return
            val dayOfWeek = currentDayOfWeek()
            val minuteOfDay = currentMinuteOfDay()
            updateState {
                copy(details = details, isLoggedIn = viewer.isLoggedIn,
                    currentUserId = viewer.userId.takeIf { viewer.isLoggedIn },
                    todayDayOfWeek = dayOfWeek, todayMinuteOfDay = minuteOfDay,
                    featuresExpanded = featuresExpanded && this.details?.features == details.features,
                    isFavorite = latestFavorites?.contains(details.overview.id) == true,
                    hasError = false)
            }
            loadExtras(details.overview.id, generation)
        } catch (cancelled: CancellationException) {
            wasCancelled = true
            throw cancelled
        } catch (_: Exception) {
            if (loadJob === job) updateState { copy(hasError = true) }
        } finally {
            if (loadJob === job) {
                loadJob = null
                updateState { copy(isLoading = false) }
                refreshIfQueued(generation, wasCancelled)
            }
        }
    }

    private fun beginLoading() {
        shelfJob?.cancel()
        updateState { copy(isLoading = true, hasError = false, shelf = null) }
    }

    private fun cancelLoads() {
        loadJob?.cancel()
        shelfJob?.cancel()
        similarJob?.cancel()
    }

    private suspend fun openRelated(action: ShopDetailAction) {
        when (action) {
            is ShopDetailAction.OpenCoffee -> openCoffee(action.id)
            is ShopDetailAction.OpenRoaster -> openRoaster(action.id)
            is ShopDetailAction.OpenSimilarShop -> openSimilarShop(action.slug)
            else -> error("Not a related entity: $action")
        }
    }

    private suspend fun openRoaster(id: String) {
        if (currentState.details?.coffee?.roasters?.any { it.id == id } == true) emitEvent(ShopDetailEvent.OpenRoaster(id))
    }

    private suspend fun openCoffee(id: String) {
        if (currentState.shelf?.coffees?.any { it.slug == id } == true) emitEvent(ShopDetailEvent.OpenCoffee(id))
    }

    private suspend fun openSimilarShop(slug: String) {
        if (currentState.similarShops.any { it.slug == slug }) emitEvent(ShopDetailEvent.OpenSimilarShop(slug))
    }

    /** Sections with their own request: the page is complete without them. */
    private fun loadExtras(slug: String, generation: Int) {
        loadedAt = TimeSource.Monotonic.markNow()
        loadShelf(slug, generation)
        loadSimilarShops(slug, generation)
    }

    /** A refresh that fails keeps the places already shown. */
    private fun loadSimilarShops(slug: String, generation: Int) {
        similarJob?.cancel()
        similarJob = viewModelScope.launch {
            val shops = detailsRepository.getSimilarShops(slug).getOrNull() ?: return@launch
            currentCoroutineContext().ensureActive()
            if (generation == sessionGeneration && currentState.details?.overview?.id == slug) {
                updateState { copy(similarShops = shops) }
            }
        }
    }

    private fun loadShelf(slug: String, generation: Int) {
        shelfJob = viewModelScope.launch {
            val shelf = detailsRepository.getCoffeeShelf(slug).getOrNull()
            currentCoroutineContext().ensureActive()
            if (generation == sessionGeneration && currentState.details?.overview?.id == slug) {
                updateState { copy(shelf = shelf) }
            }
        }
    }

    private fun updateClock() {
        val day = currentDayOfWeek()
        val minute = currentMinuteOfDay()
        updateState { copy(todayDayOfWeek = day, todayMinuteOfDay = minute) }
    }

    private fun observeSavedLists() {
        observeFavorites()
        observeWantToTry()
    }

    /** Marks come only from the list itself, so a check-in or another screen changes this page too. */
    private fun observeWantToTry() {
        val generation = sessionGeneration
        wantToTryObservation?.cancel()
        wantToTryObservation = viewModelScope.launch {
            wantToTry.observeIds().catch { if (it is CancellationException) throw it }.collect { result ->
                val ids = result.getOrNull() ?: return@collect
                if (generation == sessionGeneration) updateState { copy(wantToTryIds = ids) }
            }
        }
    }

    private suspend fun toggleWantToTry() {
        val details = currentState.details ?: return
        if (!currentState.isLoggedIn) return emitEvent(ShopDetailEvent.SignIn)
        if (currentState.isWantToTryLoading) return
        val generation = sessionGeneration
        updateState { copy(isWantToTryLoading = true) }
        try {
            val result = wantToTry.set(details, !currentState.isWantToTry)
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            if (result.isFailure && generation == sessionGeneration) emitEvent(ShopDetailEvent.WantToTryFailed)
        } finally {
            if (generation == sessionGeneration) updateState { copy(isWantToTryLoading = false) }
        }
    }

    private fun observeFavorites() {
        val generation = ++favoriteGeneration
        favoriteObservation?.cancel()
        updateState { copy(favoriteAvailable = false) }
        favoriteObservation = viewModelScope.launch {
            try {
                favoritesRepository.observeIds().collect { result ->
                    result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                    if (generation != favoriteGeneration) return@collect
                    result.getOrNull()?.let { latestFavorites = it }
                    updateState {
                        copy(
                            isFavorite = latestFavorites?.contains(details?.overview?.id ?: shopId)
                                ?: isFavorite,
                            favoriteAvailable = result.isSuccess,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (generation == favoriteGeneration) updateState { copy(favoriteAvailable = false) }
            }
        }
    }

    private suspend fun toggleFavorite() {
        if (selectCollectionsOnFavorite) {
            val shop = currentState.details?.overview?.id ?: return
            if (currentState.isLoggedIn) emitEvent(ShopDetailEvent.SelectFavoriteCollections(shop))
            else emitEvent(ShopDetailEvent.FavoriteRequiresSignIn(shop, !currentState.isFavorite))
            return
        }
        if (!canToggleFavorite() || favoriteMutationJob != null) return
        val details = currentState.details ?: return
        val job = currentCoroutineContext().job
        favoriteMutationJob = job
        val generation = sessionGeneration
        updateState { copy(isFavoriteLoading = true) }
        try {
            changeFavorite(details, job, generation)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (generation == sessionGeneration && favoriteMutationJob === job) emitEvent(ShopDetailEvent.FavoriteFailed)
        } finally {
            if (favoriteMutationJob === job) {
                favoriteMutationJob = null
                if (generation == sessionGeneration) updateState { copy(isFavoriteLoading = false) }
            }
        }
    }

    private suspend fun canToggleFavorite(): Boolean {
        if (!currentState.isLoggedIn) {
            val shop = currentState.details?.overview?.id ?: shopId
            emitEvent(ShopDetailEvent.FavoriteRequiresSignIn(shop, !currentState.isFavorite))
            return false
        }
        if (!currentState.favoriteAvailable) {
            emitEvent(ShopDetailEvent.FavoriteFailed)
            return false
        }
        return true
    }

    private suspend fun changeFavorite(details: ShopDetails, job: Job, generation: Int) {
        val newValue = !currentState.isFavorite
        val result = if (newValue) favoritesRepository.save(details)
            else favoritesRepository.remove(details.overview.id)
        result.getOrThrow()
        // Membership comes from observation, including writes from other screens and logout.
        if (generation == sessionGeneration && favoriteMutationJob === job) {
            emitEvent(ShopDetailEvent.FavoriteChanged(details.overview.id, newValue))
        }
    }

    /** Only the check-ins the screen shows (three signed in, one for guests) accept row actions. */
    private fun visibleCheckIn(id: String): ShopCheckIn? = currentState.details?.checkIns.orEmpty()
        .take(if (currentState.isLoggedIn) 3 else 1)
        .firstOrNull { it.id == id }

    private fun ownsCheckIn(checkIn: ShopCheckIn): Boolean =
        (currentState.currentUserId?.takeIf(String::isNotBlank)?.let { it == checkIn.userId } == true) ||
            currentState.details?.userCheckIns?.any { it.id == checkIn.id } == true

    private suspend fun voteCheckIn(checkInId: String) {
        val checkIn = currentState.details?.checkIns?.firstOrNull { it.id == checkInId } ?: return
        if (!currentState.isLoggedIn) {
            emitEvent(ShopDetailEvent.SignIn)
            return
        }
        if (currentState.pendingCheckInVoteId != null || voteJob != null || loadJob?.isActive == true) return
        val job = currentCoroutineContext().job
        val generation = sessionGeneration
        voteJob = job
        updateState { copy(pendingCheckInVoteId = checkInId) }
        updateCheckInVote(checkInId, ShopHelpfulVote(!checkIn.isHelpfulByCurrentUser,
            (checkIn.helpfulCount + if (checkIn.isHelpfulByCurrentUser) -1 else 1).coerceAtLeast(0)))
        submitCheckInVote(checkIn, job, generation)
    }

    private suspend fun submitCheckInVote(checkIn: ShopCheckIn, job: Job, generation: Int) {
        var wasCancelled = false
        try {
            val vote = checkInVoteRepository.setHelpful(checkIn.id, !checkIn.isHelpfulByCurrentUser).getOrThrow()
            currentCoroutineContext().ensureActive()
            if (generation == sessionGeneration && voteJob === job) updateCheckInVote(checkIn.id, vote)
        } catch (cancelled: CancellationException) {
            wasCancelled = true
            restoreCheckInVote(checkIn, job, generation)
            throw cancelled
        } catch (_: Exception) {
            if (restoreCheckInVote(checkIn, job, generation)) emitEvent(ShopDetailEvent.VoteFailed)
        } finally {
            finishCheckInVote(job, generation, wasCancelled)
        }
    }

    private fun updateCheckInVote(id: String, vote: ShopHelpfulVote) = updateState {
        val current = details ?: return@updateState this
        copy(details = current.copy(checkIns = current.checkIns.map { item ->
            if (item.id == id) item.copy(helpfulCount = vote.helpfulCount, isHelpfulByCurrentUser = vote.isHelpful) else item
        }))
    }

    private fun restoreCheckInVote(checkIn: ShopCheckIn, job: Job, generation: Int): Boolean {
        if (generation != sessionGeneration || voteJob !== job) return false
        updateCheckInVote(checkIn.id, ShopHelpfulVote(checkIn.isHelpfulByCurrentUser, checkIn.helpfulCount))
        return true
    }

    private suspend fun finishCheckInVote(job: Job, generation: Int, wasCancelled: Boolean) {
        if (voteJob !== job) return
        voteJob = null
        if (generation == sessionGeneration) updateState { copy(pendingCheckInVoteId = null) }
        refreshIfQueued(generation, wasCancelled)
    }

    private suspend fun refreshIfQueued(generation: Int, wasCancelled: Boolean) {
        if (!refreshQueued) return
        refreshQueued = false
        if (!wasCancelled && currentCoroutineContext().job.isActive && generation == sessionGeneration) {
            onAction(ShopDetailAction.Retry)
        }
    }

    private suspend fun emitEvent(event: ShopDetailEvent) {
        sendEvent(ShopDetailEventEnvelope(event, sessionGeneration))
    }

    private fun detailContext(): ShopDetailContext? {
        val overview = currentState.details?.overview ?: return null
        // The current details API maps address.slug to overview.id; it exposes no separate numeric/GUID ID.
        return overview.id.takeIf(String::isNotBlank)?.let { ShopDetailContext(shopId, it, overview.title, overview.address) }
    }
}
