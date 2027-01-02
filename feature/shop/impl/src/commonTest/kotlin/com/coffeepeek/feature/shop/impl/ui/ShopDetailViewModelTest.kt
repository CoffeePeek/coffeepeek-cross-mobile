package com.coffeepeek.feature.shop.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.shop.api.ShopDetailContext
import com.coffeepeek.feature.shop.domain.model.ShopCheckIn
import com.coffeepeek.feature.shop.domain.model.BranchCoffee
import com.coffeepeek.feature.shop.domain.model.ShopCoffeeDetails
import com.coffeepeek.feature.shop.domain.model.ShopDetails
import com.coffeepeek.feature.shop.domain.model.ShopFeature
import com.coffeepeek.feature.shop.domain.model.ShopHelpfulVote
import com.coffeepeek.feature.shop.domain.model.ShopOverview
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.model.ShopRoaster
import com.coffeepeek.feature.shop.domain.model.ShopViewer
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import com.coffeepeek.feature.shop.domain.model.BranchShelf
import com.coffeepeek.feature.shop.domain.model.SimilarShop
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInVoteRepository
import com.coffeepeek.feature.shop.domain.repository.ShopFavorites
import com.coffeepeek.feature.shop.domain.repository.ShopWantToTry
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailAction
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopDetailEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShopDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private class DetailsRepository : ShopDetailsRepository {
        var shelf: suspend (String) -> Result<BranchShelf> = { Result.success(BranchShelf("a".repeat(64), emptyList())) }
        var similar: suspend (String) -> Result<List<SimilarShop>> = { Result.success(emptyList()) }
        override suspend fun getSimilarShops(slug: String) = similar(slug)
        override suspend fun getCoffeeShelf(slug: String) = shelf(slug)
        var calls = 0
        var result: Result<ShopDetails> = Result.success(details())
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun getDetails(shopId: String): Result<ShopDetails> {
            assertEquals("shop-1", shopId)
            calls++
            val response = result
            gate?.await()
            return response
        }
    }

    @Test fun waveExplanationRequiresAClassifiedShopAndCanBeDismissed() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val model = viewModel(repository)
        runCurrent()
        model.onAction(ShopDetailAction.OpenWaveInfo)
        runCurrent()
        assertTrue(model.state.value.waveInfoVisible)
        model.onAction(ShopDetailAction.DismissWaveInfo)
        runCurrent()
        assertFalse(model.state.value.waveInfoVisible)
        repository.result = Result.success(details().copy(overview = details().overview.copy(coffeeWave = null)))
        model.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        model.onAction(ShopDetailAction.OpenWaveInfo)
        runCurrent()
        assertFalse(model.state.value.waveInfoVisible)
    }

    @Test fun guestsCanOnlyOpenCoffeesOnTheCurrentShelf() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val shelf = BranchShelf("a".repeat(64), listOf(BranchCoffee("ethiopia", "Ethiopia", "Roast", listOf(250))))
        repository.shelf = { assertEquals("shop-1", it); Result.success(shelf) }
        val model = viewModel(repository, viewer = ShopViewer(false, null))
        runCurrent()
        assertEquals(shelf, model.state.value.shelf)
        model.onAction(ShopDetailAction.OpenCoffee("hidden"))
        model.onAction(ShopDetailAction.OpenCoffee("ethiopia"))
        runCurrent()
        assertEquals(ShopDetailEvent.OpenCoffee("ethiopia"), model.events.first().event)
    }

    @Test fun guestsOpenOnlyTheSimilarShopsOnScreenAndAFailedRefreshKeepsThem() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val similar = listOf(SimilarShop("lab", "Lab"))
        repository.similar = { assertEquals("shop-1", it); Result.success(similar) }
        val model = viewModel(repository, viewer = ShopViewer(false, null))
        runCurrent()
        model.onAction(ShopDetailAction.OpenSimilarShop("hidden"))
        model.onAction(ShopDetailAction.OpenSimilarShop("lab"))
        runCurrent()
        assertEquals(ShopDetailEvent.OpenSimilarShop("lab"), model.events.first().event)
        repository.similar = { Result.failure(IllegalStateException("Offline")) }
        model.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertEquals(similar, model.state.value.similarShops)
        assertFalse(model.state.value.hasError)
    }

    @Test fun aReplacedSessionNeverReceivesLateSimilarShops() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repository = DetailsRepository()
        repository.similar = { gate.await(); Result.success(listOf(SimilarShop("lab", "Lab"))) }
        val model = viewModel(repository)
        runCurrent()
        assertFalse(model.state.value.isLoading)
        repository.similar = { Result.failure(IllegalStateException("Hidden")) }
        model.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(emptyList(), model.state.value.similarShops)
    }

    @Test fun shelfIsOptionalAndOldSessionCannotRestoreIt() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repository = DetailsRepository()
        repository.shelf = { gate.await(); Result.success(BranchShelf("a".repeat(64), emptyList())) }
        val model = viewModel(repository)
        runCurrent()
        assertFalse(model.state.value.isLoading)
        repository.shelf = { Result.failure(IllegalStateException("Hidden")) }
        model.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals("shop-1", model.state.value.details?.overview?.id)
        assertFalse(model.state.value.hasError)
        assertEquals(null, model.state.value.shelf)
    }

    private class CheckInVotes : ShopCheckInVoteRepository {
        val calls = mutableListOf<Pair<String, Boolean>>()
        var gate: CompletableDeferred<Unit>? = null
        var result: Result<ShopHelpfulVote> = Result.success(ShopHelpfulVote(true, 8))
        override suspend fun setHelpful(checkInId: String, helpful: Boolean): Result<ShopHelpfulVote> {
            calls += checkInId to helpful
            gate?.await()
            return result
        }
    }

    private class Favorites : ShopFavorites {
        val snapshots = MutableStateFlow(Result.success(emptySet<String>()))
        var saves = 0
        var removes = 0
        var gate: CompletableDeferred<Unit>? = null
        var mutationResult: Result<Unit> = Result.success(Unit)
        var saved: ShopDetails? = null

        override fun observeIds(): Flow<Result<Set<String>>> = snapshots
        override suspend fun save(shop: ShopDetails): Result<Unit> {
            assertEquals("shop-1", shop.overview.id)
            saved = shop
            saves++
            gate?.await()
            if (mutationResult.isSuccess) snapshots.value = Result.success(
                snapshots.value.getOrThrow() + shop.overview.id,
            )
            return mutationResult
        }
        override suspend fun remove(shopId: String): Result<Unit> {
            assertEquals("shop-1", shopId)
            removes++
            gate?.await()
            if (mutationResult.isSuccess) snapshots.value = Result.success(
                snapshots.value.getOrThrow() - shopId,
            )
            return mutationResult
        }
    }

    private class WantToTry : ShopWantToTry {
        val ids = MutableStateFlow(Result.success(emptySet<String>()))
        val writes = mutableListOf<Boolean>()
        var result: Result<Unit> = Result.success(Unit)

        override fun observeIds(): Flow<Result<Set<String>>> = ids
        override suspend fun set(shop: ShopDetails, wanted: Boolean): Result<Unit> {
            writes += wanted
            if (result.isSuccess) ids.value = Result.success(if (wanted) setOf(shop.overview.id) else emptySet())
            return result
        }
    }

    private fun viewModel(
        details: DetailsRepository = DetailsRepository(),
        favorites: Favorites = Favorites(),
        wantToTry: ShopWantToTry = WantToTry(),
        viewer: ShopViewer = ShopViewer(true, "viewer"),
        checkInVotes: CheckInVotes = CheckInVotes(),
        viewerProvider: suspend () -> Result<ShopViewer> = { Result.success(viewer) },
        dayProvider: () -> Int = { 1 },
        minuteProvider: () -> Int? = { null },
        resumeRefreshAfter: kotlin.time.Duration = kotlin.time.Duration.ZERO,
        selectCollectionsOnFavorite: Boolean = false,
    ): ShopDetailViewModel = ShopDetailViewModel(
        shopId = "shop-1", detailsRepository = details,
        checkInVoteRepository = checkInVotes, favoritesRepository = favorites, wantToTry = wantToTry,
        currentViewer = viewerProvider, currentDayOfWeek = dayProvider, currentMinuteOfDay = minuteProvider,
        resumeRefreshAfter = resumeRefreshAfter, selectCollectionsOnFavorite = selectCollectionsOnFavorite)
        .also { store.put("detail", it) }

    @Test fun bookmarkPlansAndDropsTheVisitWithoutTouchingFavorites() = runTest(dispatcher) {
        val favorites = Favorites()
        val wantToTry = WantToTry()
        val viewModel = viewModel(favorites = favorites, wantToTry = wantToTry)
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleWantToTry); runCurrent()
        assertTrue(viewModel.state.value.isWantToTry)
        viewModel.onAction(ShopDetailAction.ToggleWantToTry); runCurrent()
        assertFalse(viewModel.state.value.isWantToTry)
        assertEquals(listOf(true, false), wantToTry.writes)
        assertEquals(0, favorites.saves + favorites.removes)
    }

    @Test fun aCheckInThatClearsThePlanUnmarksTheOpenPage() = runTest(dispatcher) {
        val wantToTry = WantToTry()
        val viewModel = viewModel(wantToTry = wantToTry)
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleWantToTry); runCurrent()
        assertTrue(viewModel.state.value.isWantToTry)
        wantToTry.ids.value = Result.success(emptySet()); runCurrent()
        assertFalse(viewModel.state.value.isWantToTry)
    }

    @Test fun failedBookmarkReportsItselfAndKeepsTheConfirmedMark() = runTest(dispatcher) {
        val wantToTry = WantToTry().apply { result = Result.failure(IllegalStateException("offline")) }
        val viewModel = viewModel(wantToTry = wantToTry)
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleWantToTry); runCurrent()
        assertEquals(ShopDetailEvent.WantToTryFailed, viewModel.events.first().event)
        assertFalse(viewModel.state.value.isWantToTry)
        assertFalse(viewModel.state.value.isWantToTryLoading)
    }

    @Test fun guestBookmarkAsksToSignInWithoutWriting() = runTest(dispatcher) {
        val wantToTry = WantToTry()
        val viewModel = viewModel(wantToTry = wantToTry, viewer = ShopViewer(false, null))
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleWantToTry); runCurrent()
        assertEquals(ShopDetailEvent.SignIn, viewModel.events.first().event)
        assertTrue(wantToTry.writes.isEmpty())
    }

    @Test fun collectionHeartRequestsSelectionWithoutChangingFavoriteForEitherState() = runTest(dispatcher) {
        val favorites = Favorites()
        val model = viewModel(favorites = favorites, selectCollectionsOnFavorite = true)
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { model.events.collect { events += it.event } }
        runCurrent()
        model.onAction(ShopDetailAction.ToggleFavorite); runCurrent()
        favorites.snapshots.value = Result.success(setOf("shop-1")); runCurrent()
        model.onAction(ShopDetailAction.ToggleFavorite); runCurrent()
        assertEquals(listOf<ShopDetailEvent>(ShopDetailEvent.SelectFavoriteCollections("shop-1"),
            ShopDetailEvent.SelectFavoriteCollections("shop-1")), events)
        assertEquals(0, favorites.saves)
        assertEquals(0, favorites.removes)
        assertTrue(model.state.value.isFavorite)
    }

    @Test fun checkInGalleryKeepsExplicitOriginalAndRejectsGuestHiddenRows() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val row = ShopCheckIn("visit", "author", "shop-1", "", "", "", null,
            listOf("/signed-original"), listOf("/feed"), null, photoDetailUrls = listOf("/detail"))
        repository.result = Result.success(details().copy(checkIns = listOf(row, row.copy(id = "hidden"))))
        val model = viewModel(details = repository, viewer = ShopViewer(false, null))
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { model.events.collect { events += it.event } }
        runCurrent()
        model.onAction(ShopDetailAction.OpenCheckInPhoto("hidden", 0))
        model.onAction(ShopDetailAction.OpenCheckInPhoto("visit", 1))
        runCurrent()
        assertTrue(events.isEmpty())
        model.onAction(ShopDetailAction.OpenCheckInPhoto("visit", 0))
        runCurrent()
        assertEquals<List<ShopDetailEvent>>(listOf(ShopDetailEvent.OpenPhoto(listOf("/detail"), 0, listOf("/signed-original"))), events)
    }

    @Test fun loadAndLocalExpansionAreIndependentOfNavigation() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(details = repository)
        runCurrent()
        assertEquals(1, repository.calls)
        assertEquals("Coffee", viewModel.state.value.details?.overview?.title)
        assertEquals(1, viewModel.state.value.todayDayOfWeek)
        assertFalse(viewModel.state.value.isLoading)
        viewModel.onAction(ShopDetailAction.ToggleSchedule)
        viewModel.onAction(ShopDetailAction.ToggleFeatures)
        runCurrent()
        assertTrue(viewModel.state.value.scheduleExpanded)
        assertTrue(viewModel.state.value.featuresExpanded)
        viewModel.onAction(ShopDetailAction.OpenMap)
        runCurrent()
        assertEquals(ShopDetailEvent.OpenMap(53.9, 27.5, "Coffee"), viewModel.events.first().event)
    }

    @Test fun publicAuthorUsesCanonicalVisibleRowAndDoesNotExposeHiddenGuestAuthors() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(
            checkIn().copy(id = "visible", authorSlug = "canonical", username = "Author", authorAvatarUrl = "issued-avatar"),
            checkIn().copy(id = "hidden", authorSlug = "hidden-author"),
        ))) }
        val model = viewModel(details = repository, viewer = ShopViewer(false, null))
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { model.events.collect { events += it.event } }
        runCurrent()
        model.onAction(ShopDetailAction.OpenAuthor("hidden"))
        model.onAction(ShopDetailAction.OpenAuthor("missing"))
        model.onAction(ShopDetailAction.OpenAuthor("visible")); runCurrent()
        assertEquals(listOf<ShopDetailEvent>(ShopDetailEvent.OpenAuthor("canonical", "Author", "issued-avatar")), events)
        repository.result = Result.success(details().copy(checkIns = listOf(checkIn().copy(id = "visible"))))
        model.onAction(ShopDetailAction.Retry); runCurrent()
        model.onAction(ShopDetailAction.OpenAuthor("visible")); runCurrent()
        assertEquals(1, events.size)
    }

    @Test fun guestCannotBlockEvenTheVisiblePreviewAuthor() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = (1..5).map {
            checkIn().copy(id = "visit-$it", authorId = "author-$it", authorSlug = "slug-$it", username = "Author") })) }
        val model = viewModel(details = repository, viewer = ShopViewer(false, null))
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { model.events.collect { events += it.event } }
        runCurrent()
        model.onAction(ShopDetailAction.BlockAuthor("visit-2"))
        model.onAction(ShopDetailAction.BlockAuthor("missing"))
        model.onAction(ShopDetailAction.BlockAuthor("visit-1")); runCurrent()
        assertTrue(events.isEmpty())
    }

    @Test fun signedInBlockingPreservesTheVisibleAuthorsPublicIdentity() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(
            checkIn().copy(authorId = "public-author", authorSlug = "author-slug", username = "Author")))) }
        val model = viewModel(details = repository, viewer = ShopViewer(true, "viewer"))
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { model.events.collect { events += it.event } }
        runCurrent()
        model.onAction(ShopDetailAction.BlockAuthor(checkIn().id)); runCurrent()
        assertEquals(listOf<ShopDetailEvent>(ShopDetailEvent.BlockAuthor(
            com.coffeepeek.feature.shop.api.ShopCheckInAuthor("public-author", "author-slug", "Author", null))), events)
    }

    @Test fun signedInBlockingRejectsOwnersUnknownViewerAndUnrenderedRows() = runTest(dispatcher) {
        for (viewer in listOf(ShopViewer(true, null), ShopViewer(true, "viewer"))) {
            val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = (1..4).map {
                checkIn().copy(id = "visit-$it", authorSlug = if (it == 4) "other" else "viewer") })) }
            val model = viewModel(details = repository, viewer = viewer)
            val events = mutableListOf<ShopDetailEvent>()
            backgroundScope.launch { model.events.collect { events += it.event } }
            runCurrent()
            (1..4).forEach { model.onAction(ShopDetailAction.BlockAuthor("visit-$it")) }; runCurrent()
            assertTrue(events.isEmpty())
        }
    }

    @Test fun duplicateLoadsAreGuardedWhilePending() = runTest(dispatcher) {
        val details = DetailsRepository().apply { gate = CompletableDeferred() }
        val viewModel = viewModel(details)
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertEquals(1, details.calls)
        details.gate!!.complete(Unit)
        runCurrent()
    }

    @Test fun localClockIsUpdatedOnReturnAndScheduleExpansionWithoutAnotherFirstLoad() = runTest(dispatcher) {
        var day = 1
        var minute = 600
        val repository = DetailsRepository()
        val viewModel = viewModel(repository, dayProvider = { day }, minuteProvider = { minute })
        runCurrent()
        assertEquals(600, viewModel.state.value.todayMinuteOfDay)
        day = 2
        minute = 540
        viewModel.onAction(ShopDetailAction.Resume)
        runCurrent()
        assertEquals(1, repository.calls)
        assertEquals(2, viewModel.state.value.todayDayOfWeek)
        assertEquals(540, viewModel.state.value.todayMinuteOfDay)
        minute = 720
        viewModel.onAction(ShopDetailAction.ToggleSchedule)
        runCurrent()
        assertEquals(720, viewModel.state.value.todayMinuteOfDay)
        assertTrue(viewModel.state.value.scheduleExpanded)
    }

    @Test fun featuresStayExpandedOnSameSnapshotButCollapseWhenTheListChanges() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleFeatures)
        runCurrent()
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertTrue(viewModel.state.value.featuresExpanded)
        repository.result = Result.success(repository.result.getOrThrow().copy(
            features = listOf(ShopFeature("Выпечка", "bakery", false))))
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertFalse(viewModel.state.value.featuresExpanded)
    }

    @Test fun loadFailureCanRetry() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.failure(IllegalStateException("hidden")) }
        val viewModel = viewModel(repository, viewer = ShopViewer(false, null))
        runCurrent()
        assertTrue(viewModel.state.value.hasError)
        assertFalse(viewModel.state.value.isLoading)
        repository.result = Result.success(details())
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertFalse(viewModel.state.value.hasError)
    }

    @Test fun refreshFailureKeepsLoadedContentAndCanRetry() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(details = repository)
        runCurrent()
        val loaded = viewModel.state.value.details
        repository.result = Result.failure(IllegalStateException("refresh failed"))
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertEquals(loaded, viewModel.state.value.details)
        assertTrue(viewModel.state.value.hasError)
        assertFalse(viewModel.state.value.isLoading)
        repository.result = Result.success(details())
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertFalse(viewModel.state.value.hasError)
        assertEquals(3, repository.calls)
    }

    @Test fun sessionFailureDoesNotRestorePreviousAccountsPrivateDetails() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(userCheckIns = listOf(checkIn()))) }
        val viewModel = viewModel(details = repository)
        runCurrent()
        assertTrue(viewModel.state.value.details!!.userCheckIns.isNotEmpty())
        repository.result = Result.failure(IllegalStateException("session refresh failed"))
        viewModel.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        assertEquals(null, viewModel.state.value.details)
        assertTrue(viewModel.state.value.hasError)
        assertFalse(viewModel.state.value.isLoggedIn)
    }

    @Test fun favoriteToggleUsesLocalRepositoryAndGuardsDuplicateMutation() = runTest(dispatcher) {
        val favorites = Favorites().apply { gate = CompletableDeferred() }
        val viewModel = viewModel(favorites = favorites)
        runCurrent()
        assertTrue(viewModel.state.value.favoriteAvailable)
        assertFalse(viewModel.state.value.isFavorite)
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(1, favorites.saves)
        assertEquals(details(), favorites.saved)
        assertTrue(viewModel.state.value.isFavoriteLoading)
        favorites.gate!!.complete(Unit)
        runCurrent()
        assertTrue(viewModel.state.value.isFavorite)
        assertFalse(viewModel.state.value.isFavoriteLoading)
        assertEquals(ShopDetailEvent.FavoriteChanged("shop-1", true), viewModel.events.first().event)
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(1, favorites.removes)
        assertFalse(viewModel.state.value.isFavorite)
    }

    @Test fun aShopOpenedThroughAnAliasIsFavoritedAndUnfavoritedByItsCanonicalSlug() = runTest(dispatcher) {
        val canonical = details().let { it.copy(overview = it.overview.copy(id = "canonical-slug")) }
        val saved = mutableListOf<String>()
        val removed = mutableListOf<String>()
        val ids = MutableStateFlow(Result.success(emptySet<String>()))
        val favorites = object : ShopFavorites {
            override fun observeIds(): Flow<Result<Set<String>>> = ids
            override suspend fun save(shop: ShopDetails): Result<Unit> {
                saved += shop.overview.id; ids.value = Result.success(ids.value.getOrThrow() + shop.overview.id); return Result.success(Unit)
            }
            override suspend fun remove(shopId: String): Result<Unit> {
                removed += shopId; ids.value = Result.success(ids.value.getOrThrow() - shopId); return Result.success(Unit)
            }
        }
        val repository = object : ShopDetailsRepository {
            override suspend fun getSimilarShops(slug: String) = Result.success(emptyList<com.coffeepeek.feature.shop.domain.model.SimilarShop>())
            override suspend fun getCoffeeShelf(slug: String) = Result.failure<BranchShelf>(IllegalStateException("No shelf"))
            override suspend fun getDetails(shopId: String): Result<ShopDetails> { assertEquals("alias", shopId); return Result.success(canonical) }
        }
        val viewModel = ShopDetailViewModel(shopId = "alias", detailsRepository = repository,
            checkInVoteRepository = CheckInVotes(), favoritesRepository = favorites, wantToTry = WantToTry(),
            currentViewer = { Result.success(ShopViewer(true, "viewer")) }, currentDayOfWeek = { 1 }, currentMinuteOfDay = { null },
            resumeRefreshAfter = kotlin.time.Duration.ZERO).also { store.put("alias", it) }
        runCurrent()
        val events = mutableListOf<ShopDetailEvent>()
        backgroundScope.launch { viewModel.events.collect { events += it.event } }
        viewModel.onAction(ShopDetailAction.ToggleFavorite); runCurrent()
        assertEquals(listOf("canonical-slug"), saved)
        assertTrue(viewModel.state.value.isFavorite)
        viewModel.onAction(ShopDetailAction.ToggleFavorite); runCurrent()
        assertEquals(listOf("canonical-slug"), removed)
        assertFalse(viewModel.state.value.isFavorite)
        assertEquals<List<ShopDetailEvent>>(listOf(ShopDetailEvent.FavoriteChanged("canonical-slug", true), ShopDetailEvent.FavoriteChanged("canonical-slug", false)), events)
    }

    @Test fun guestFavoriteAsksTheAppToKeepTheIntentAcrossSignIn() = runTest(dispatcher) {
        val favorites = Favorites()
        val viewModel = viewModel(favorites = favorites, viewer = ShopViewer(false, null))
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(ShopDetailEvent.FavoriteRequiresSignIn("shop-1", true), viewModel.events.first().event)
        assertEquals(0, favorites.saves)
    }

    @Test fun favoriteFailureDoesNotChangeMembershipAndUnavailableStorageDisablesMutation() = runTest(dispatcher) {
        val favorites = Favorites().apply { mutationResult = Result.failure(IllegalStateException("secret")) }
        val viewModel = viewModel(favorites = favorites)
        runCurrent()
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(ShopDetailEvent.FavoriteFailed, viewModel.events.first().event)
        assertFalse(viewModel.state.value.isFavorite)
        favorites.snapshots.value = Result.failure(IllegalStateException("unavailable"))
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertFalse(viewModel.state.value.favoriteAvailable)
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(1, favorites.saves)
        assertEquals(ShopDetailEvent.FavoriteFailed, viewModel.events.first().event)
    }

    @Test fun externalFavoriteChangesAndLogoutClearAreObservedWithoutReloadingDetails() = runTest(dispatcher) {
        val favorites = Favorites()
        val repository = DetailsRepository()
        val viewModel = viewModel(details = repository, favorites = favorites)
        runCurrent()
        favorites.snapshots.value = Result.success(setOf(details().overview.id))
        runCurrent()
        assertTrue(viewModel.state.value.isFavorite)
        favorites.snapshots.value = Result.success(emptySet())
        runCurrent()
        assertFalse(viewModel.state.value.isFavorite)
        assertEquals(1, repository.calls)
        assertEquals(0, favorites.saves)
        assertEquals(0, favorites.removes)
        store.clear()
        runCurrent()
        assertEquals(0, favorites.snapshots.subscriptionCount.value)
    }

    @Test fun observationFailureDisablesWritesAndRecoveryRestoresAuthoritativeMembership() = runTest(dispatcher) {
        val favorites = Favorites()
        val viewModel = viewModel(favorites = favorites)
        runCurrent()
        favorites.snapshots.value = Result.success(setOf(details().overview.id))
        runCurrent()
        favorites.snapshots.value = Result.failure(IllegalStateException("read failure"))
        runCurrent()
        assertTrue(viewModel.state.value.isFavorite)
        assertFalse(viewModel.state.value.favoriteAvailable)
        viewModel.onAction(ShopDetailAction.ToggleFavorite)
        runCurrent()
        assertEquals(0, favorites.removes)
        favorites.snapshots.value = Result.success(emptySet())
        runCurrent()
        assertFalse(viewModel.state.value.isFavorite)
        assertTrue(viewModel.state.value.favoriteAvailable)
    }

    @Test fun detailResponseCannotOverwriteFavoriteChangesObservedDuringLoading() = runTest(dispatcher) {
        val favorites = Favorites()
        val repository = DetailsRepository().apply { gate = CompletableDeferred() }
        val viewModel = viewModel(details = repository, favorites = favorites)
        runCurrent()
        favorites.snapshots.value = Result.success(setOf(details().overview.id))
        runCurrent()
        repository.gate!!.complete(Unit)
        runCurrent()
        assertTrue(viewModel.state.value.isFavorite)
        assertEquals(1, favorites.snapshots.subscriptionCount.value)
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        assertEquals(1, favorites.snapshots.subscriptionCount.value)
    }

    @Test fun shopActionsEmitPlatformAgnosticEvents() = runTest(dispatcher) {
        val viewModel = viewModel()
        runCurrent()

        viewModel.onAction(ShopDetailAction.Share)
        viewModel.onAction(ShopDetailAction.SuggestChange)
        viewModel.onAction(ShopDetailAction.OpenRoute)
        runCurrent()

        assertEquals(ShopDetailEvent.ShareShop("/shops/coffee", "Coffee"), viewModel.events.first().event)
        assertEquals(ShopDetailEvent.SuggestChange(ShopDetailContext("shop-1", "shop-1", "Coffee")), viewModel.events.first().event)
        assertEquals(ShopDetailEvent.OpenRoute(53.9, 27.5), viewModel.events.first().event)
    }

    @Test fun guestSuggestChangeRequiresSignIn() = runTest(dispatcher) {
        val viewModel = viewModel(viewer = ShopViewer(false, null))
        runCurrent()

        viewModel.onAction(ShopDetailAction.SuggestChange)
        runCurrent()

        assertEquals(ShopDetailEvent.SignIn, viewModel.events.first().event)
    }

    @Test fun guestDoesNotSeeAccountCheckInsFromDetailsResponse() = runTest(dispatcher) {
        val repository = DetailsRepository().apply {
            result = Result.success(details().copy(userCheckIns = listOf(
                ShopCheckIn("check-in-1", "someone", "shop-1", "private", "2026-10-02",
                    "2026-10-02", null, emptyList(), emptyList(), null),
            )))
        }
        val viewModel = viewModel(details = repository, viewer = ShopViewer(false, null))
        runCurrent()

        assertTrue(viewModel.state.value.details?.userCheckIns.isNullOrEmpty())
    }

    @Test fun checkInVoteUsesVisitRepositoryAndGuardsAllVotesUntilCompletion() = runTest(dispatcher) {
        val visits = CheckInVotes().apply { gate = CompletableDeferred() }
        val repository = DetailsRepository().apply {
            result = Result.success(details().copy(checkIns = listOf(checkIn(), checkIn().copy(id = "visit-2"))))
        }
        val viewModel = viewModel(details = repository, checkInVotes = visits)
        runCurrent()
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit-2"))
        runCurrent()
        assertEquals(listOf("visit" to true), visits.calls)
        assertEquals("visit", viewModel.state.value.pendingCheckInVoteId)
        assertTrue(viewModel.state.value.details!!.checkIns.first().isHelpfulByCurrentUser)
        assertEquals(1, viewModel.state.value.details!!.checkIns.first().helpfulCount)
        visits.gate!!.complete(Unit)
        runCurrent()
        val voted = viewModel.state.value.details!!.checkIns.first()
        assertTrue(voted.isHelpfulByCurrentUser)
        assertEquals(8, voted.helpfulCount)
        assertEquals(null, viewModel.state.value.pendingCheckInVoteId)
        visits.result = Result.success(ShopHelpfulVote(false, 7))
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        runCurrent()
        assertEquals("visit" to false, visits.calls.last())
        assertFalse(viewModel.state.value.details!!.checkIns.first().isHelpfulByCurrentUser)
    }

    @Test fun voteFailureKeepsCheckInAndResetsPendingState() = runTest(dispatcher) {
        val visits = CheckInVotes().apply { result = Result.failure(IllegalStateException("rejected")) }
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(checkIn()))) }
        val viewModel = viewModel(details = repository, checkInVotes = visits)
        runCurrent()
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        runCurrent()
        assertEquals(ShopDetailEvent.VoteFailed, viewModel.events.first().event)
        assertEquals(checkIn(), viewModel.state.value.details!!.checkIns.single())
        assertEquals(null, viewModel.state.value.pendingCheckInVoteId)
    }

    @Test fun ownCheckInsAllowVotingButRejectReportingByAuthorOrPersonalVisitId() = runTest(dispatcher) {
        for (viewer in listOf(ShopViewer(true, "author"), ShopViewer(true, null))) {
            val visits = CheckInVotes()
            val repository = DetailsRepository().apply { result = Result.success(details().copy(
                checkIns = listOf(checkIn()), userCheckIns = listOf(checkIn()),
            )) }
            val viewModel = viewModel(details = repository, checkInVotes = visits, viewer = viewer)
            runCurrent()
            viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
            viewModel.onAction(ShopDetailAction.ReportCheckIn("visit"))
            runCurrent()
            assertEquals(listOf("visit" to true), visits.calls)
            // Back must be the next event: owner report emitted nothing.
            viewModel.onAction(ShopDetailAction.Back)
            runCurrent()
            assertEquals(ShopDetailEvent.Back, viewModel.events.first().event)
        }
    }

    @Test fun checkInNavigationDoesNotDependOnReviewEligibility() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(checkIn()))) }
        val viewModel = viewModel(details = repository)
        runCurrent()
        viewModel.onAction(ShopDetailAction.OpenCheckIn)
        viewModel.onAction(ShopDetailAction.OpenCheckIns)
        viewModel.onAction(ShopDetailAction.ReportCheckIn("visit"))
        runCurrent()
        assertEquals(ShopDetailEvent.CreateCheckIn(ShopDetailContext("shop-1", "shop-1", "Coffee")), viewModel.events.first().event)
        assertEquals(ShopDetailEvent.OpenCheckIns("shop-1"), viewModel.events.first().event)
        assertEquals(ShopDetailEvent.ReportCheckIn("visit"), viewModel.events.first().event)
    }

    @Test fun guestCheckInMutationsRequestSignInWithoutCallingRepository() = runTest(dispatcher) {
        val visits = CheckInVotes()
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(checkIn()))) }
        val viewModel = viewModel(details = repository, checkInVotes = visits, viewer = ShopViewer(false, null))
        runCurrent()
        viewModel.onAction(ShopDetailAction.OpenCheckIn)
        viewModel.onAction(ShopDetailAction.ReportCheckIn("visit"))
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        runCurrent()
        repeat(3) { assertEquals(ShopDetailEvent.SignIn, viewModel.events.first().event) }
        assertTrue(visits.calls.isEmpty())
    }

    @Test fun resumeSkipsInitialDuplicateAndRefreshesWhenReturning() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(details = repository)
        viewModel.onAction(ShopDetailAction.Resume)
        runCurrent()
        assertEquals(1, repository.calls)
        repository.result = Result.success(details().copy(overview = details().overview.copy(title = "Updated")))
        viewModel.onAction(ShopDetailAction.Resume)
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals("Updated", viewModel.state.value.details!!.overview.title)
    }

    @Test fun detailsAreRequestedWhileTheViewerIsStillLoading() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val gate = CompletableDeferred<Unit>()
        val model = viewModel(details = repository, viewerProvider = { gate.await(); Result.success(ShopViewer(true, "viewer")) })
        runCurrent()
        assertEquals(1, repository.calls)
        assertTrue(model.state.value.isLoading)
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, repository.calls)
        assertFalse(model.state.value.isLoading)
    }

    @Test fun quickReturnKeepsTheLoadedPageWithoutAnotherRequest() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(resumeRefreshAfter = kotlin.time.Duration.parse("2m"), details = repository)
        viewModel.onAction(ShopDetailAction.Resume)
        runCurrent()
        viewModel.onAction(ShopDetailAction.Resume)
        viewModel.onAction(ShopDetailAction.Resume)
        runCurrent()
        assertEquals(1, repository.calls)
    }

    @Test fun sessionChangeCancelsPreviousLoadAndClearsPrivateDetailsBeforeRefresh() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { result = Result.success(details().copy(userCheckIns = listOf(checkIn()))) }
        var viewer = ShopViewer(true, "viewer")
        val viewModel = viewModel(details = repository, viewerProvider = { Result.success(viewer) })
        runCurrent()
        assertEquals(1, viewModel.state.value.details!!.userCheckIns.size)
        val oldGate = CompletableDeferred<Unit>()
        repository.gate = oldGate
        viewModel.onAction(ShopDetailAction.Retry)
        runCurrent()
        viewer = ShopViewer(false, null)
        repository.gate = CompletableDeferred()
        viewModel.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        assertEquals(null, viewModel.state.value.details)
        assertFalse(viewModel.state.value.isLoggedIn)
        assertTrue(viewModel.state.value.isLoading)
        repository.gate!!.complete(Unit)
        runCurrent()
        assertTrue(viewModel.state.value.details!!.userCheckIns.isEmpty())
        assertFalse(viewModel.state.value.isLoading)
        oldGate.complete(Unit)
        runCurrent()
        assertTrue(viewModel.state.value.details!!.userCheckIns.isEmpty())
    }

    @Test fun refreshSignalsDuringVoteAreCoalescedAndPreserveTheServerVote() = runTest(dispatcher) {
        val votes = CheckInVotes().apply { gate = CompletableDeferred() }
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(checkIn()))) }
        val viewModel = viewModel(details = repository, checkInVotes = votes)
        runCurrent()
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        runCurrent()
        viewModel.onAction(ShopDetailAction.Refresh(1))
        viewModel.onAction(ShopDetailAction.Refresh(2))
        runCurrent()
        assertEquals(1, repository.calls)
        repository.result = Result.success(details().copy(checkIns = listOf(
            checkIn().copy(helpfulCount = 8, isHelpfulByCurrentUser = true))))
        votes.gate!!.complete(Unit)
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals(8, viewModel.state.value.details!!.checkIns.single().helpfulCount)
        assertTrue(viewModel.state.value.details!!.checkIns.single().isHelpfulByCurrentUser)
        viewModel.onAction(ShopDetailAction.Refresh(2))
        runCurrent()
        assertEquals(2, repository.calls)
    }

    @Test fun postWriteSignalDuringLoadRequestsANewerSnapshotAfterTheOldReply() = runTest(dispatcher) {
        val repository = DetailsRepository().apply { gate = CompletableDeferred() }
        val viewModel = viewModel(repository)
        runCurrent()
        repository.result = Result.success(details().copy(overview = details().overview.copy(title = "After write")))
        viewModel.onAction(ShopDetailAction.Refresh(1))
        viewModel.onAction(ShopDetailAction.Refresh(2))
        runCurrent()
        assertEquals(1, repository.calls)
        repository.gate!!.complete(Unit)
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals("After write", viewModel.state.value.details!!.overview.title)
    }

    @Test fun sessionGenerationIsIdempotentAndAnOlderSignalCannotRestoreTheAccount() = runTest(dispatcher) {
        val repository = DetailsRepository()
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onAction(ShopDetailAction.SessionChanged(2))
        runCurrent()
        viewModel.onAction(ShopDetailAction.SessionChanged(2))
        viewModel.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals(2, viewModel.state.value.sessionGeneration)
    }

    @Test fun formContextKeepsCallerIdentitySeparateFromTheLoadedPublicSlug() = runTest(dispatcher) {
        val repository = DetailsRepository().apply {
            result = Result.success(details().copy(overview = details().overview.copy(id = "public-coffee-slug")))
        }
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onAction(ShopDetailAction.OpenCheckIn)
        runCurrent()
        val envelope = viewModel.events.first()
        assertEquals(0, envelope.sessionGeneration)
        assertEquals(ShopDetailEvent.CreateCheckIn(ShopDetailContext("shop-1", "public-coffee-slug", "Coffee")), envelope.event)
    }

    @Test fun missingCanonicalPathDoesNotInventAShareLinkFromTheId() = runTest(dispatcher) {
        val repository = DetailsRepository().apply {
            result = Result.success(details().copy(overview = details().overview.copy(canonicalPath = null)))
        }
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onAction(ShopDetailAction.Share)
        viewModel.onAction(ShopDetailAction.Back)
        runCurrent()
        assertEquals(ShopDetailEvent.Back, viewModel.events.first().event)
    }

    @Test fun voteReplyFromPreviousSessionCannotMutateNewSessionOrEmitFailure() = runTest(dispatcher) {
        val visits = CheckInVotes().apply { gate = CompletableDeferred() }
        val repository = DetailsRepository().apply { result = Result.success(details().copy(checkIns = listOf(checkIn()))) }
        var viewer = ShopViewer(true, "viewer")
        val viewModel = viewModel(details = repository, checkInVotes = visits, viewerProvider = { Result.success(viewer) })
        runCurrent()
        viewModel.onAction(ShopDetailAction.VoteCheckInHelpful("visit"))
        runCurrent()
        viewer = ShopViewer(false, null)
        viewModel.onAction(ShopDetailAction.SessionChanged(1))
        runCurrent()
        visits.gate!!.complete(Unit)
        runCurrent()
        assertFalse(viewModel.state.value.details!!.checkIns.single().isHelpfulByCurrentUser)
        assertEquals(null, viewModel.state.value.pendingCheckInVoteId)
    }
}

private fun checkIn() = ShopCheckIn("visit", "author", "shop-1", "Coffee", "2026-10-01", "2026-10-01",
    null, emptyList(), emptyList(), ShopRating(4, 4, 4))

private fun details() = ShopDetails(
    overview = ShopOverview("shop-1", "Coffee", null, null, 53.9, 27.5,
        null, 0, true, emptyList(), coffeeWave = 1, canonicalPath = "/shops/coffee"),
    menu = null,
    schedules = emptyList(),
    coffee = ShopCoffeeDetails(roasters = listOf(ShopRoaster("roaster-1", "Roaster", "https://photo/roaster"))),
    contact = null,
    features = listOf(ShopFeature("Wi-Fi", "wifi", false), ShopFeature("Эспрессо", "espresso", true)),
    userCheckIns = emptyList<ShopCheckIn>(),
)
