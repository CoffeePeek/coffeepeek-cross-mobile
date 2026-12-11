package com.coffeepeek.feature.discovery.impl.editorial

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.discovery.api.EditorialCollectionsAnalytics
import com.coffeepeek.feature.discovery.api.DiscoveryFavorites
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.impl.FakeAccount
import com.coffeepeek.feature.discovery.impl.FakeFavorites
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class EditorialViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val repository = FakeEditorialRepository()
    private val favorites = FakeFavorites()
    private val account = FakeAccount()
    private val events = mutableListOf<EditorialEvent>()
    private lateinit var model: EditorialViewModel

    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun TestScope.start(placement: EditorialPlacement = EditorialPlacement.Detail, analytics: EditorialCollectionsAnalytics? = null,
        personal: DiscoveryFavorites = favorites, cities: List<CityEntry> = emptyList()) {
        model = if (analytics == null) EditorialViewModel(repository, personal, account, placement, "filter", cities = { Result.success(cities) })
        else EditorialViewModel(repository, personal, account, placement, "filter", analytics, cities = { Result.success(cities) })
        store.put("editorial", model)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.collect { events += it } }
        act(EditorialAction.Context("minsk", "ru", true))
    }

    private fun TestScope.act(action: EditorialAction) {
        model.onAction(action)
        runCurrent()
    }

    @Test fun feedReadsTwoPublicCardsWithoutPersonalRequests() = runTest(dispatcher) {
        start(EditorialPlacement.Feed)
        assertEquals(10, repository.listRequests.single().limit)
        assertEquals("minsk", repository.listRequests.single().city)
        assertTrue(favorites.collectionRequests.isEmpty())
        assertTrue(favorites.changes.isEmpty())
        assertTrue(repository.detailRequests.isEmpty())
    }

    @Test fun unchangedLandingPresentationDoesNotRefreshEditorialData() = runTest(dispatcher) {
        start(EditorialPlacement.Feed)
        act(EditorialAction.Context("minsk", "ru", true))
        act(EditorialAction.Context("minsk", "ru", true))
        assertEquals(1, repository.listRequests.size)
    }

    @Test fun latePreviousCityCannotReplaceTheCurrentCity() = runTest(dispatcher) {
        val reply = CompletableDeferred<Result<EditorialPage<EditorialCollectionSummary>>>()
        repository.list = { request ->
            if (request.city == "minsk") withContext(NonCancellable) { reply.await() }
            else Result.success(EditorialPage(listOf(summary(slug = "brest")), null))
        }
        start(EditorialPlacement.Feed)
        act(EditorialAction.Context("brest", "be-BY", true))
        reply.complete(Result.success(EditorialPage(listOf(summary(slug = "old")), null)))
        runCurrent()
        assertEquals("brest", model.state.value.collections.single().slug)
        assertEquals("be", repository.listRequests.last().locale)
    }

    @Test fun citySelectionReloadsFirstPageAndDiscardsPreviousCursor() = runTest(dispatcher) {
        repository.list = { Result.success(EditorialPage(listOf(summary()), "cursor")) }
        start(EditorialPlacement.Catalog, cities = listOf(CityEntry("minsk", "Минск"), CityEntry("brest", "Брест")))
        act(EditorialAction.SelectCity("brest"))
        assertEquals("brest", repository.listRequests.last().city)
        assertNull(repository.listRequests.last().cursor)
        assertEquals(20, repository.listRequests.last().limit)
    }

    @Test fun noCityRequestsThePublicGlobalCatalogWithoutAnExtraScopeToggle() = runTest(dispatcher) {
        start(EditorialPlacement.Catalog)
        act(EditorialAction.SelectCity(null))
        assertNull(repository.listRequests.last().city)
        assertNull(model.state.value.citySlug)
    }

    @Test fun inactiveCatalogDoesNotLoadUntilItBecomesVisibleAgain() = runTest(dispatcher) {
        start(EditorialPlacement.Catalog)
        act(EditorialAction.Context("minsk", "ru", false))
        val count = repository.listRequests.size
        act(EditorialAction.Refresh)
        act(EditorialAction.LoadMore)
        assertEquals(count, repository.listRequests.size)
        act(EditorialAction.Context("minsk", "ru", true))
        assertEquals(count + 1, repository.listRequests.size)
        assertNull(repository.listRequests.last().cursor)
    }

    @Test fun hiddenSessionRejectsLateResponsesAndOpenActions() = runTest(dispatcher) {
        val reply = CompletableDeferred<Result<EditorialCollectionDetail>>()
        repository.document = { withContext(NonCancellable) { reply.await() } }
        start()
        act(EditorialAction.Context("minsk", "ru", false))
        reply.complete(Result.success(EditorialCollectionDetail(summary(), listOf(place("late")))))
        runCurrent()
        act(EditorialAction.OpenShop("late"))
        assertNull(model.state.value.detail)
        assertTrue(events.isEmpty())
        assertFalse(model.state.value.isRefreshing)
    }

    @Test fun invalidCursorReloadsPublishedRevisionInsteadOfMerging() = runTest(dispatcher) {
        start()
        val replacement = CompletableDeferred<Result<EditorialCollectionDetail>>()
        repository.document = { replacement.await() }
        repository.page = { Result.failure(EditorialCollectionFailure(EditorialCollectionFailureKind.InvalidCursor)) }
        act(EditorialAction.LoadMore)
        assertNull(model.state.value.detail)
        assertTrue(model.state.value.isLoading)
        replacement.complete(Result.success(EditorialCollectionDetail(summary("r2"), listOf(place("new")))))
        runCurrent()
        assertEquals(2, repository.detailRequests.size)
        assertEquals("r2", model.state.value.detail?.summary?.publishedRevisionId)
        assertEquals(listOf("new"), model.state.value.places.map { it.shop.id })
        assertNull(model.state.value.nextCursor)
    }

    @Test fun refreshingDetailDropsLatePageFromPreviousRevision() = runTest(dispatcher) {
        start()
        val page = CompletableDeferred<Result<EditorialPage<EditorialCollectionPlace>>>()
        repository.page = { withContext(NonCancellable) { page.await() } }
        act(EditorialAction.LoadMore)
        repository.document = { Result.success(EditorialCollectionDetail(summary("r2"), listOf(place("new")))) }
        act(EditorialAction.Refresh)
        page.complete(Result.success(EditorialPage(listOf(place("stale")), "stale-cursor")))
        runCurrent()
        assertEquals(listOf("new"), model.state.value.places.map { it.shop.id })
        assertNull(model.state.value.nextCursor)
    }

    @Test fun unavailableRefreshClearsContentAndDisablesShareAndShop() = runTest(dispatcher) {
        start()
        repository.document = { Result.failure(EditorialCollectionFailure(EditorialCollectionFailureKind.Unavailable)) }
        act(EditorialAction.Refresh)
        act(EditorialAction.Share)
        act(EditorialAction.OpenShop("a"))
        assertTrue(model.state.value.unavailable)
        assertNull(model.state.value.detail)
        assertTrue(model.state.value.places.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test fun pagingKeepsEditorialOrderAndDeduplicatesRepeatedShop() = runTest(dispatcher) {
        start()
        repository.page = { Result.success(EditorialPage(listOf(place("a"), place("b"), place("c")), null)) }
        act(EditorialAction.LoadMore)
        assertEquals(listOf("a", "b", "c"), model.state.value.places.map { it.shop.id })
        assertEquals(listOf("first-cursor"), repository.itemRequests)
    }

    @Test fun guestHeartUsesExistingCollectionPickerBeforeSignInFallback() = runTest(dispatcher) {
        account.key.value = null
        favorites.collectionsEnabled = true
        start()
        act(EditorialAction.Favorite("a"))
        assertEquals(listOf("a"), favorites.collectionRequests)
        assertTrue(events.isEmpty())
        assertTrue(favorites.changes.isEmpty())
    }

    @Test fun guestFallbackRequiresSignInAndDoesNotWrite() = runTest(dispatcher) {
        account.key.value = null
        start()
        act(EditorialAction.Favorite("a"))
        assertEquals(listOf<EditorialEvent>(EditorialEvent.SignIn), events)
        assertTrue(favorites.changes.isEmpty())
    }

    @Test fun favoriteStreamEmissionBeforeCompletionCannotToggleSuccessBack() = runTest(dispatcher) {
        start()
        favorites.set = { shop, desired ->
            favorites.flow.value = if (desired) setOf(shop.id) else emptySet()
            yield()
            Result.success(Unit)
        }
        act(EditorialAction.Favorite("a"))
        assertTrue(model.state.value.places.single().shop.isFavorite)
        assertEquals(listOf("a" to true), favorites.changes)
        assertTrue(model.state.value.favoritePending.isEmpty())
    }

    @Test fun accountReplacementRevokesPendingFavoriteCompletion() = runTest(dispatcher) {
        start()
        val reply = CompletableDeferred<Result<Unit>>()
        favorites.set = { _, _ -> withContext(NonCancellable) { reply.await() } }
        act(EditorialAction.Favorite("a"))
        account.key.value = "two"
        runCurrent()
        reply.complete(Result.success(Unit))
        runCurrent()
        assertTrue(model.state.value.favoritePending.isEmpty())
        assertTrue(model.state.value.favoriteIds.isEmpty())
        assertNull(model.state.value.favoriteFailure)
    }

    @Test fun staleFavoriteObserverCannotRepopulateAfterAccountReplacement() = runTest(dispatcher) {
        val personal = DelayedEditorialFavorites(account)
        start(personal = personal)
        account.key.value = "two"
        runCurrent()
        personal.oldIds.complete(setOf("old"))
        runCurrent()
        assertEquals(setOf("new"), model.state.value.favoriteIds)
    }

    @Test fun returningToSameAccountStillRejectsOldFavoriteCompletion() = runTest(dispatcher) {
        start()
        val old = CompletableDeferred<Result<Unit>>()
        val current = CompletableDeferred<Result<Unit>>()
        favorites.set = { _, _ -> withContext(NonCancellable) { old.await() } }
        act(EditorialAction.Favorite("a"))
        changeAccount("two")
        changeAccount("one")
        favorites.set = { _, _ -> current.await() }
        act(EditorialAction.Favorite("a"))
        old.complete(Result.success(Unit))
        runCurrent()
        assertEquals(setOf("a"), model.state.value.favoritePending)
        assertTrue(model.state.value.favoriteIds.isEmpty())
        current.complete(Result.failure(IllegalStateException("offline")))
        runCurrent()
        assertEquals("a", model.state.value.favoriteFailure)
    }

    private fun TestScope.changeAccount(key: String) {
        account.key.value = key
        runCurrent()
    }

    @Test fun shareUsesServerCanonicalPathAndOpenTelemetryUsesPublishedIdentity() = runTest(dispatcher) {
        val calls = mutableListOf<String>()
        val analytics = object : EditorialCollectionsAnalytics {
            override fun shopOpened(collectionSlug: String, revision: String, shopSlug: String, position: Int) {
                calls += "$collectionSlug/$revision/$shopSlug/$position"
            }
        }
        start(analytics = analytics)
        act(EditorialAction.Share)
        act(EditorialAction.OpenShop("a"))
        assertEquals(EditorialEvent.Share("/collections/filter"), events.first())
        assertEquals(listOf("filter/r1/a/1"), calls)
    }
}
