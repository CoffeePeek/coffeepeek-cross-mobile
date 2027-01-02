package com.coffeepeek.feature.profile.impl.ui

import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileError
import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.profile.api.OwnProfile
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.api.ProfileCheckInLike
import com.coffeepeek.feature.profile.api.ProfileCheckInLikes
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibilityState
import com.coffeepeek.feature.profile.api.ProfileSnapshotStore
import com.coffeepeek.feature.profile.api.PublicCheckInsPort
import com.coffeepeek.feature.profile.domain.ProfileAddress
import com.coffeepeek.feature.profile.domain.PublicFavoriteKind
import com.coffeepeek.feature.profile.domain.PublicProfile
import com.coffeepeek.feature.profile.domain.PublicProfileActivity
import com.coffeepeek.feature.profile.domain.PublicProfileAuthenticationRequired
import com.coffeepeek.feature.profile.domain.PublicProfileCheckIn
import com.coffeepeek.feature.profile.domain.PublicProfileCheckInPage
import com.coffeepeek.feature.profile.domain.PublicProfileConnection
import com.coffeepeek.feature.profile.domain.PublicProfileConnectionKind
import com.coffeepeek.feature.profile.domain.PublicProfileConnectionsPage
import com.coffeepeek.feature.profile.domain.PublicProfileData
import com.coffeepeek.feature.profile.domain.PublicProfileFavorite
import com.coffeepeek.feature.profile.domain.PublicProfileFollowState
import com.coffeepeek.feature.profile.domain.PublicProfileStats
import com.coffeepeek.feature.profile.domain.PublicProfileUnavailable
import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileAction
import com.coffeepeek.feature.profile.impl.ui.model.PublicProfileEvent
import com.coffeepeek.feature.profile.impl.ui.data.currentPublicProfileDate
import com.coffeepeek.feature.profile.impl.ui.data.filteredCheckIns
import com.coffeepeek.feature.profile.impl.createProfileSnapshotStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the previous `PublicProfileViewModelTest`: the same account, pagination and staleness guarantees, now against ports. */
@OptIn(ExperimentalCoroutinesApi::class)
class PublicProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private var nextKey = 0
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private fun model(
        slug: String = "canonical",
        data: FakeData = FakeData(),
        accounts: FakeAccounts = FakeAccounts(),
        visibility: ProfileAuthorVisibility = ProfileAuthorVisibility.None,
        snapshots: ProfileSnapshotStore = ProfileSnapshotStore.None,
    ) = PublicProfileViewModel(slug, data, data, accounts, data, visibility, snapshots).also { store.put("profile-${nextKey++}", it) }

    @Test fun confirmedLikesUpdateTheCounterAndTheCachedRoute() = runTest(dispatcher) {
        val snapshots = createProfileSnapshotStore()
        val accounts = FakeAccounts("viewer")
        val data = rows(checkIn("one").copy(helpfulCount = 4))
        data.like = { id, helpful ->
            assertEquals("one", id)
            assertTrue(helpful)
            Result.success(ProfileCheckInLike(true, 9))
        }
        val vm = model(data = data, accounts = accounts, snapshots = snapshots)
        runCurrent()
        assertEquals(4, vm.state.value.checkIns.single().helpfulCount)
        toggleLike(vm)
        assertEquals(9, vm.state.value.checkIns.single().helpfulCount)
        assertTrue(vm.state.value.checkIns.single().isHelpfulByCurrentUser)
        assertEquals(9, model(data = data, accounts = accounts, snapshots = snapshots).state.value.checkIns.single().helpfulCount)
    }

    @Test fun unlikingUsesTheCountConfirmedByTheServer() = runTest(dispatcher) {
        val data = rows(checkIn("one").copy(helpfulCount = 4, isHelpfulByCurrentUser = true))
        data.like = { _, helpful ->
            assertFalse(helpful)
            Result.success(ProfileCheckInLike(false, 2))
        }
        val vm = model(data = data, accounts = FakeAccounts("viewer"))
        runCurrent()
        toggleLike(vm)
        assertEquals(2, vm.state.value.checkIns.single().helpfulCount)
        assertFalse(vm.state.value.checkIns.single().isHelpfulByCurrentUser)
        assertTrue(vm.state.value.pendingLikeIds.isEmpty())
    }

    @Test fun duplicateTapsSendOneVoteAndFailurePreservesThePreviousCount() = runTest(dispatcher) {
        val reply = CompletableDeferred<Result<ProfileCheckInLike>>()
        var calls = 0
        val data = rows(checkIn("one").copy(helpfulCount = 4))
        data.like = { _, _ ->
            calls++
            reply.await()
        }
        val vm = model(data = data, accounts = FakeAccounts("viewer"))
        runCurrent()
        toggleLike(vm)
        assertEquals(setOf("one"), vm.state.value.pendingLikeIds)
        toggleLike(vm)
        assertEquals(1, calls)
        reply.complete(Result.failure(IllegalStateException("offline")))
        runCurrent()
        assertEquals(4, vm.state.value.checkIns.single().helpfulCount)
        assertFalse(vm.state.value.checkIns.single().isHelpfulByCurrentUser)
        assertEquals(setOf("one"), vm.state.value.likeErrorIds)
        assertTrue(vm.state.value.pendingLikeIds.isEmpty())
    }

    @Test fun guestsOpenSignInBeforeSendingALike() = runTest(dispatcher) {
        val vm = model(data = rows(checkIn("one")))
        runCurrent()
        toggleLike(vm)
        assertEquals(PublicProfileEvent.RequireLogin, vm.events.first())
        assertTrue(vm.state.value.pendingLikeIds.isEmpty())
    }

    @Test fun aStalledVoteCanBeRetriedAfterItsTimeout() = runTest(dispatcher) {
        val data = rows(checkIn("one").copy(helpfulCount = 4))
        data.like = { _, _ -> awaitCancellation() }
        val vm = model(data = data, accounts = FakeAccounts("viewer"))
        runCurrent()
        toggleLike(vm)
        advanceTimeBy(15_001)
        runCurrent()
        assertEquals(setOf("one"), vm.state.value.likeErrorIds)
        assertTrue(vm.state.value.pendingLikeIds.isEmpty())
        data.like = { _, _ -> Result.success(ProfileCheckInLike(true, 5)) }
        toggleLike(vm)
        assertEquals(5, vm.state.value.checkIns.single().helpfulCount)
        assertTrue(vm.state.value.likeErrorIds.isEmpty())
    }

    @Test fun aLateLikeCannotChangeAReplacementSession() = runTest(dispatcher) {
        val reply = CompletableDeferred<Result<ProfileCheckInLike>>()
        val accounts = FakeAccounts("viewer")
        val data = rows(checkIn("one").copy(helpfulCount = 4))
        data.like = { _, _ -> withContext(NonCancellable) { reply.await() } }
        val vm = model(data = data, accounts = accounts)
        runCurrent()
        toggleLike(vm)
        accounts.replaceSession()
        runCurrent()
        reply.complete(Result.success(ProfileCheckInLike(true, 99)))
        runCurrent()
        assertEquals(4, vm.state.value.checkIns.single().helpfulCount)
        assertFalse(vm.state.value.checkIns.single().isHelpfulByCurrentUser)
        assertTrue(vm.state.value.pendingLikeIds.isEmpty())
    }

    @Test fun aRefreshWaitsForTheVoteBeforeReadingItsUpdatedCount() = runTest(dispatcher) {
        val reply = CompletableDeferred<Result<ProfileCheckInLike>>()
        var count = 4
        var reads = 0
        val data = FakeData()
        data.checkIns = { _, _ ->
            reads++
            Result.success(PublicProfileCheckInPage(listOf(checkIn("one").copy(helpfulCount = count)), null))
        }
        data.like = { _, _ -> reply.await().also { count = it.getOrThrow().helpfulCount } }
        val vm = model(data = data, accounts = FakeAccounts("viewer"))
        runCurrent()
        toggleLike(vm)
        vm.onAction(PublicProfileAction.Refresh)
        runCurrent()
        assertEquals(1, reads)
        reply.complete(Result.success(ProfileCheckInLike(true, 5)))
        runCurrent()
        assertEquals(2, reads)
        assertEquals(5, vm.state.value.checkIns.single().helpfulCount)
    }

    @Test fun returningToTheProfileReloadsLikesAfterTheInitialResume() = runTest(dispatcher) {
        var count = 4
        val data = FakeData().apply {
            checkIns = { _, _ -> Result.success(PublicProfileCheckInPage(listOf(checkIn("one").copy(helpfulCount = count)), null)) }
        }
        val vm = model(data = data)
        runCurrent()
        vm.onAction(PublicProfileAction.Resume)
        runCurrent()
        count = 7
        vm.onAction(PublicProfileAction.Resume)
        runCurrent()
        assertEquals(7, vm.state.value.checkIns.single().helpfulCount)
    }

    @Test
    fun slowCheckInRequestStopsLoadingAndCanBeRetried() = runTest(dispatcher) {
        val data = FakeData().apply { checkIns = { _, _ -> awaitCancellation() } }
        val vm = model(data = data)
        runCurrent()
        assertTrue(vm.state.value.isLoadingCheckIns)
        advanceTimeBy(15_000)
        runCurrent()
        assertFalse(vm.state.value.isLoadingCheckIns)
        assertEquals(PublicProfileError.CheckIns, vm.state.value.checkInsError)
        data.checkIns = { _, _ -> Result.success(PublicProfileCheckInPage(listOf(checkIn("after-retry")), null)) }
        vm.onAction(PublicProfileAction.RetryCheckIns)
        runCurrent()
        assertEquals(listOf("after-retry"), vm.state.value.checkIns.map { it.id })
        assertNull(vm.state.value.checkInsError)
    }

    @Test
    fun dayFilterIncludesBothKindsAcrossPagesAndCanBeCleared() = runTest(dispatcher) {
        val data = FakeData().apply {
            checkIns = { _, cursor ->
                val rows = if (cursor == null) listOf(
                    checkIn("shop").copy(occurredAt = "2026-10-14T22:30:00Z"),
                    checkIn("previous").copy(occurredAt = "2026-10-14", isHome = true),
                ) else listOf(checkIn("home").copy(isHome = true))
                Result.success(PublicProfileCheckInPage(rows, "next"))
            }
        }
        val vm = model(data = data)
        runCurrent()
        vm.onAction(PublicProfileAction.SelectCheckInDate("2026-10-15"))
        runCurrent()
        assertEquals(listOf("shop"), vm.state.value.filteredCheckIns().map { it.id })
        vm.onAction(PublicProfileAction.LoadMoreCheckIns)
        runCurrent()
        assertEquals(listOf("shop", "home"), vm.state.value.filteredCheckIns().map { it.id })
        assertFalse(vm.state.value.hasMoreCheckIns)
        vm.onAction(PublicProfileAction.SelectCheckInDate("2026-10-15"))
        runCurrent()
        assertEquals(listOf("shop", "previous", "home"), vm.state.value.filteredCheckIns().map { it.id })
    }

    @Test fun ownHistoryHeaderDoesNotFetchThePublicFeed() = runTest(dispatcher) {
        var requests = 0
        val data = FakeData().apply { checkIns = { _, _ ->
            requests++
            Result.success(PublicProfileCheckInPage(emptyList(), null))
        } }
        val model = PublicProfileViewModel("canonical", data, data, FakeAccounts(), data, includeCheckIns = false)
        store.put("own-header", model)
        runCurrent()
        assertNotNull(model.state.value.profile)
        model.onAction(PublicProfileAction.Refresh)
        runCurrent()
        assertEquals(0, requests)
    }

    @Test
    fun recreatedRouteShowsCompleteSnapshotBeforeRefreshAndKeepsItOnNetworkFailure() = runTest(dispatcher) {
        val snapshots = createProfileSnapshotStore()
        val accounts = FakeAccounts("owner", ownProfile("canonical"))
        val data = FakeData().apply {
            profile = { Result.success(PublicProfile("canonical", "nickname", "about", null,
                PublicProfileStats(2, 1, 0, 17), emptyList(), null, authorId = "author")) }
            checkIns = { _, _ -> Result.success(PublicProfileCheckInPage(listOf(checkIn("saved")), null)) }
            activity = { year, month -> Result.success(PublicProfileActivity("$year-${month.toString().padStart(2, '0')}", setOf(2))) }
        }
        model(data = data, accounts = accounts, snapshots = snapshots)
        runCurrent()
        data.profile = { Result.failure(IllegalStateException("offline")) }
        val again = model(data = data, accounts = accounts, snapshots = snapshots)
        assertFalse(again.state.value.isLoading)
        assertEquals("nickname", again.state.value.profile?.nickname)
        assertEquals(listOf("saved"), again.state.value.checkIns.map { it.id })
        assertEquals(setOf(2), again.state.value.profile?.activity?.activeDays)
        runCurrent()
        assertEquals(PublicProfileError.Load, again.state.value.error)
        assertEquals(listOf("saved"), again.state.value.checkIns.map { it.id })
    }

    @Test
    fun accountReplacementAndVisibilityRevisionNeverRestorePreviousSnapshot() = runTest(dispatcher) {
        val snapshots = createProfileSnapshotStore()
        val accounts = FakeAccounts("owner", ownProfile("canonical"))
        val visibility = FakeVisibility()
        val data = FakeData().apply {
            profile = { Result.success(PublicProfile("canonical", "nickname", null, null,
                PublicProfileStats(2, 1, 0, 17), emptyList(), null, authorId = "author")) }
        }
        model(data = data, accounts = accounts, visibility = visibility, snapshots = snapshots)
        runCurrent()
        accounts.signIn(null)
        accounts.signIn("owner")
        val newSession = model(data = data, accounts = accounts, visibility = visibility, snapshots = snapshots)
        assertNull(newSession.state.value.profile)
        visibility.publish(ProfileAuthorVisibilityState(revision = 2))
        val revised = model(data = data, accounts = accounts, visibility = visibility, snapshots = snapshots)
        assertNull(revised.state.value.profile)
    }

    @Test
    fun sameAccountSessionReplacementClearsVisibleProfileBeforeRefresh() = runTest(dispatcher) {
        val accounts = FakeAccounts("owner", ownProfile("canonical"))
        val data = FakeData()
        val vm = model(data = data, accounts = accounts)
        runCurrent()
        assertNotNull(vm.state.value.profile)
        val next = CompletableDeferred<PublicProfile>()
        data.profile = { Result.success(next.await()) }
        accounts.replaceSession()
        try {
            runCurrent()
            assertNull(vm.state.value.profile)
            assertTrue(vm.state.value.isLoading)
        } finally {
            next.complete(PublicProfile("canonical", "nickname", null, null,
                PublicProfileStats(2, 1, 0, 17), emptyList(), null))
        }
    }

    @Test fun checkInActionAvailabilityTracksTheAccountInsteadOfSurvivingLogout() = runTest(dispatcher) {
        val accounts = FakeAccounts()
        val model = model(accounts = accounts)
        runCurrent()
        assertFalse(model.state.value.isSignedIn)
        accounts.signIn("viewer")
        runCurrent()
        assertTrue(model.state.value.isSignedIn)
        accounts.signIn(null)
        runCurrent()
        assertFalse(model.state.value.isSignedIn)
    }

    private fun TestScope.events(model: PublicProfileViewModel): List<PublicProfileEvent> =
        mutableListOf<PublicProfileEvent>().also { list -> backgroundScope.launch { model.events.collect { list += it } } }

    @Test fun publicViewNeverReadsOrRetainsGlobalFavoritesEvenWhenTheProfilePayloadContainsThem() = runTest(dispatcher) {
        val favorite = PublicProfileFavorite("private", "Private favorite", PublicFavoriteKind.CoffeeShop)
        for (account in listOf(FakeAccounts(), FakeAccounts("viewer", ownProfile("viewer")))) {
            var reads = 0
            val data = FakeData().apply {
                profile = { Result.success(PublicProfile("canonical", "Author", null, null,
                    PublicProfileStats(0, 0, 0, 0), listOf(favorite), null)) }
                favorites = { reads++; Result.success(listOf(favorite)) }
            }
            val vm = model("canonical", data, account)
            runCurrent()
            vm.onAction(PublicProfileAction.RetryFavorites)
            runCurrent()
            assertEquals(0, reads)
            assertTrue(vm.state.value.profile!!.favorites.isEmpty())
        }
    }

    @Test fun theWeeklyStreakComesFromActivityAndSurvivesARefreshThatCannotReadIt() = runTest(dispatcher) {
        var fails = false
        val data = FakeData().apply {
            val known = profile("canonical").getOrThrow().copy(authorId = "author")
            profile = { Result.success(known) }
            activity = { year, month ->
                if (fails) Result.failure(IllegalStateException("offline"))
                else Result.success(PublicProfileActivity("$year-$month", if ("$year-${month.toString().padStart(2, '0')}" == currentPublicProfileDate().take(7))
                    setOf(currentPublicProfileDate().takeLast(2).toInt()) else emptySet()))
            }
        }
        val vm = model(data = data)
        runCurrent()
        assertEquals(1, vm.state.value.profile?.stats?.streakWeeks)
        fails = true
        vm.onAction(PublicProfileAction.Refresh)
        runCurrent()
        assertEquals(1, vm.state.value.profile?.stats?.streakWeeks)
    }

    @Test fun theFavoritesCountIsUnknownToVisitorsAndAfterAFailure() = runTest(dispatcher) {
        val visitor = model(accounts = FakeAccounts("visitor"))
        val failed = model("canonical", FakeData().apply { favorites = { Result.failure(IllegalStateException("offline")) } },
            FakeAccounts("owner", ownProfile("canonical")))
        val owner = model("canonical", accounts = FakeAccounts("owner", ownProfile("canonical")))
        runCurrent()
        assertNull(visitor.state.value.favoritesCount)
        assertNull(failed.state.value.favoritesCount)
        assertEquals(0, owner.state.value.favoritesCount)
    }

    @Test fun globalFavoritesLoadOnlyAfterTheViewedProfileIsVerifiedAsOwned() = runTest(dispatcher) {
        val gate = CompletableDeferred<OwnProfile>()
        val accounts = FakeAccounts("owner").apply { load = { Result.success(gate.await()) } }
        var reads = 0
        val data = FakeData().apply { favorites = { reads++; Result.success(emptyList()) } }
        val vm = model("canonical", data, accounts)
        runCurrent()
        assertEquals(0, reads)
        gate.complete(ownProfile("canonical"))
        runCurrent()
        assertTrue(vm.state.value.isOwnProfile)
        assertEquals(1, reads)
    }

    @Test
    fun canonicalAuthorPaginationDeduplicatesAndFailedCursorRetryStartsAtFirstPage() = runTest(dispatcher) {
        val requests = mutableListOf<Pair<String, String?>>()
        var failNextPage = true
        val data = FakeData().apply {
            checkIns = { slug, cursor ->
                requests += slug to cursor
                when {
                    cursor == null -> Result.success(PublicProfileCheckInPage(listOf(checkIn("one")), "next"))
                    failNextPage -> { failNextPage = false; Result.failure(IllegalStateException("Cursor expired")) }
                    else -> Result.success(PublicProfileCheckInPage(listOf(checkIn("one"), checkIn("two")), null))
                }
            }
        }
        val vm = model("alias", data); runCurrent()
        assertEquals<List<Pair<String, String?>>>(listOf("canonical" to null), requests)
        vm.onAction(PublicProfileAction.LoadMoreCheckIns); runCurrent()
        assertNotNull(vm.state.value.checkInsError)
        vm.onAction(PublicProfileAction.LoadMoreCheckIns); runCurrent()
        assertEquals(2, requests.size)
        vm.onAction(PublicProfileAction.RetryCheckIns); runCurrent()
        assertEquals<Pair<String, String?>>("canonical" to null, requests.last())
        vm.onAction(PublicProfileAction.LoadMoreCheckIns); runCurrent()
        assertEquals(listOf("one", "two"), vm.state.value.checkIns.map { it.id })
        assertFalse(vm.state.value.hasMoreCheckIns)
    }

    @Test
    fun favoriteAndActivityFailuresDoNotHideProfileAndCanBeRetriedIndependently() = runTest(dispatcher) {
        val data = FakeData().apply {
            favorites = { Result.failure(IllegalStateException("Favorites unavailable")) }
            activity = { _, _ -> Result.failure(IllegalStateException("Activity unavailable")) }
        }
        val vm = model("alias", data, FakeAccounts("owner", ownProfile("canonical"))); runCurrent()
        assertNotNull(vm.state.value.profile)
        assertNull(vm.state.value.error)
        assertNotNull(vm.state.value.favoritesError)
        assertNotNull(vm.state.value.activityError)
        assertTrue(vm.state.value.profile!!.favorites.isEmpty())
        assertNull(vm.state.value.profile!!.activity)
        data.favorites = { Result.success(listOf(PublicProfileFavorite("drink:matcha", "Матча", PublicFavoriteKind.Drink, drinkSlug = "matcha"))) }
        vm.onAction(PublicProfileAction.RetryFavorites); runCurrent()
        assertEquals("Матча", vm.state.value.profile!!.favorites.single().title)
        assertNull(vm.state.value.favoritesError)
        assertNotNull(vm.state.value.activityError)
        data.activity = { year, month -> Result.success(PublicProfileActivity("$year-${month.toString().padStart(2, '0')}", setOf(3), totalCheckIns = 7, checkInCounts = mapOf(3 to 7))) }
        vm.onAction(PublicProfileAction.RetryActivity); runCurrent()
        assertEquals(7, vm.state.value.profile!!.activity!!.totalCheckIns)
        assertNull(vm.state.value.activityError)
    }

    @Test
    fun guestFollowRequestsLoginAndAuthenticatedFollowUsesExactServerCount() = runTest(dispatcher) {
        val accounts = FakeAccounts()
        var mutations = 0
        val data = FakeData().apply {
            follow = { slug, desired ->
                assertEquals("canonical", slug)
                mutations++
                Result.success(PublicProfileFollowState(desired, if (desired) 91 else 2))
            }
        }
        val vm = model("alias", data, accounts)
        val events = events(vm); runCurrent()
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertEquals(listOf<PublicProfileEvent>(PublicProfileEvent.RequireLogin), events)
        assertEquals(0, mutations)
        accounts.signIn("alice"); runCurrent()
        vm.onAction(PublicProfileAction.ToggleFollow); vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertEquals(1, mutations)
        assertTrue(vm.state.value.isFollowing)
        assertEquals(91, vm.state.value.profile!!.stats.followers)
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertFalse(vm.state.value.isFollowing)
        assertEquals(2, vm.state.value.profile!!.stats.followers)
    }

    @Test
    fun failedFollowPreservesPreviousStateAndUnauthorizedResponseRequestsLogin() = runTest(dispatcher) {
        val data = FakeData().apply { follow = { _, _ -> Result.failure(PublicProfileAuthenticationRequired()) } }
        val vm = model("canonical", data, FakeAccounts("alice", ownProfile("someone-else")))
        val events = events(vm); runCurrent()
        val oldCount = vm.state.value.profile!!.stats.followers
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertFalse(vm.state.value.isFollowing)
        assertEquals(oldCount, vm.state.value.profile!!.stats.followers)
        assertFalse(vm.state.value.isFollowLoading)
        assertNotNull(vm.state.value.followError)
        assertEquals(listOf<PublicProfileEvent>(PublicProfileEvent.RequireLogin), events)
    }

    @Test
    fun ownCanonicalProfileOpenedThroughAliasCannotBeFollowed() = runTest(dispatcher) {
        var mutations = 0
        val data = FakeData().apply { follow = { _, desired -> mutations++; Result.success(PublicProfileFollowState(desired, 18)) } }
        val vm = model("old-alias", data, FakeAccounts("account-id", ownProfile("canonical")))
        val events = events(vm); runCurrent()
        assertTrue(vm.state.value.isOwnProfile)
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertEquals(0, mutations)
        assertFalse(vm.state.value.isFollowing)
        assertFalse(vm.state.value.isFollowLoading)
        assertTrue(events.isEmpty())
    }

    @Test
    fun accountIdMatchingAnotherPublicSlugDoesNotMakeItOwnProfile() = runTest(dispatcher) {
        var mutations = 0
        val data = FakeData().apply { follow = { _, desired -> mutations++; Result.success(PublicProfileFollowState(desired, 18)) } }
        val vm = model("canonical", data, FakeAccounts("canonical", ownProfile("different"))); runCurrent()
        assertFalse(vm.state.value.isOwnProfile)
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertEquals(1, mutations)
    }

    @Test
    fun ownCanonicalPathMatchesEvenWhenCachedSlugIsAnAlias() = runTest(dispatcher) {
        val data = FakeData().apply {
            profile = { Result.success(PublicProfile("canonical", "nickname", null, null,
                PublicProfileStats(2, 1, 0, 17), emptyList(), null, canonicalPath = "/users/canonical")) }
        }
        val vm = model("alias", data, FakeAccounts("account-id", ownProfile("old-name", "/users/canonical/"))); runCurrent()
        assertTrue(vm.state.value.isOwnProfile)
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertFalse(vm.state.value.isFollowLoading)
    }

    @Test
    fun cachedAddressChangesUpdateOwnershipAndGuardFollowBeforeCollectorRuns() = runTest(dispatcher) {
        val accounts = FakeAccounts("account-id", ownProfile("different"))
        var mutations = 0
        val data = FakeData().apply { follow = { _, desired -> mutations++; Result.success(PublicProfileFollowState(desired, 18)) } }
        val vm = model("canonical", data, accounts); runCurrent()
        // The same display name is not an identity match.
        assertFalse(vm.state.value.isOwnProfile)
        accounts.publish(ownProfile("canonical"))
        vm.onAction(PublicProfileAction.ToggleFollow)
        runCurrent()
        assertTrue(vm.state.value.isOwnProfile)
        assertEquals(0, mutations)
        accounts.publish(ownProfile("different")); runCurrent()
        assertFalse(vm.state.value.isOwnProfile)
        vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
        assertEquals(1, mutations)
    }

    @Test
    fun followWaitsForUnknownOwnIdentityAndDoesNotMutateOwnProfile() = runTest(dispatcher) {
        val loaded = CompletableDeferred<OwnProfile>()
        val accounts = FakeAccounts("account-id").apply { load = { Result.success(loaded.await()) } }
        var mutations = 0
        val data = FakeData().apply { follow = { _, desired -> mutations++; Result.success(PublicProfileFollowState(desired, 18)) } }
        val vm = model("canonical", data, accounts)
        try {
            runCurrent()
            vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
            assertEquals(0, mutations)
            loaded.complete(ownProfile("canonical")); runCurrent()
            assertTrue(vm.state.value.isOwnProfile)
            assertFalse(vm.state.value.isFollowLoading)
            assertEquals(0, mutations)
        } finally { loaded.complete(ownProfile("canonical")) }
    }

    @Test
    fun accountChangeRejectsOldCachedOwnershipUntilCurrentIdentityLoadsAndLogoutClearsIt() = runTest(dispatcher) {
        val loaded = CompletableDeferred<OwnProfile>()
        val accounts = FakeAccounts("alice", ownProfile("canonical"))
        val vm = model("canonical", FakeData(), accounts)
        val events = events(vm)
        try {
            runCurrent()
            assertTrue(vm.state.value.isOwnProfile)
            accounts.load = { Result.success(loaded.await()) }
            accounts.signIn("bob"); runCurrent()
            assertFalse(vm.state.value.isOwnProfile)
            assertEquals("canonical", accounts.cachedOwnProfile()?.address?.slug)
            loaded.complete(ownProfile("different")); runCurrent()
            assertFalse(vm.state.value.isOwnProfile)
            accounts.publish(ownProfile("canonical")); runCurrent()
            assertTrue(vm.state.value.isOwnProfile)
            accounts.signIn(null); runCurrent()
            assertFalse(vm.state.value.isOwnProfile)
            vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
            assertEquals(listOf<PublicProfileEvent>(PublicProfileEvent.RequireLogin), events)
        } finally { loaded.complete(ownProfile("different")) }
    }

    @Test
    fun oldAccountsLateFollowCannotChangeNewViewersProfile() = runTest(dispatcher) {
        val deferred = CompletableDeferred<PublicProfileFollowState>()
        val accounts = FakeAccounts("alice", ownProfile("someone-else"))
        val data = FakeData().apply { follow = { _, _ -> withContext(NonCancellable) { Result.success(deferred.await()) } } }
        val vm = model("canonical", data, accounts)
        try {
            runCurrent()
            vm.onAction(PublicProfileAction.ToggleFollow); runCurrent()
            assertTrue(vm.state.value.isFollowLoading)
            accounts.signIn("bob"); runCurrent()
            deferred.complete(PublicProfileFollowState(true, 99)); runCurrent()
            assertFalse(vm.state.value.isFollowing)
            assertEquals(17, vm.state.value.profile!!.stats.followers)
            assertFalse(vm.state.value.isFollowLoading)
        } finally { deferred.complete(PublicProfileFollowState(true, 99)) }
    }

    @Test
    fun changingActivityMonthRejectsLateOldMonthResponse() = runTest(dispatcher) {
        val deferred = CompletableDeferred<PublicProfileActivity>()
        var first = true
        val data = FakeData().apply {
            activity = { year, month ->
                if (first) { first = false; withContext(NonCancellable) { Result.success(deferred.await()) } }
                else Result.success(PublicProfileActivity("$year-${month.toString().padStart(2, '0')}", setOf(2)))
            }
        }
        val vm = model("canonical", data)
        try {
            runCurrent()
            vm.onAction(PublicProfileAction.ChangeActivityMonth("2025-02")); runCurrent()
            assertEquals("2025-02", vm.state.value.profile!!.activity!!.month)
            deferred.complete(PublicProfileActivity("2026-10", setOf(10))); runCurrent()
            assertEquals("2025-02", vm.state.value.profile!!.activity!!.month)
            assertEquals(setOf(2), vm.state.value.profile!!.activity!!.activeDays)
        } finally { deferred.complete(PublicProfileActivity("2026-10", emptySet())) }
    }

    @Test
    fun invalidActivityMonthsAreIgnored() = runTest(dispatcher) {
        val vm = model(); runCurrent()
        val month = vm.state.value.activityMonth
        for (bad in listOf("2026-13", "1999-12", "2101-01", "2026-1", "soon", "")) {
            vm.onAction(PublicProfileAction.ChangeActivityMonth(bad)); runCurrent()
            assertEquals(month, vm.state.value.activityMonth, "'$bad'")
        }
    }

    @Test
    fun connectionsRespectServerPaginationDeduplicateAndSwitchKinds() = runTest(dispatcher) {
        val requests = mutableListOf<Pair<PublicProfileConnectionKind, Int>>()
        val data = FakeData().apply {
            connections = { kind, page ->
                requests += kind to page
                Result.success(PublicProfileConnectionsPage(
                    if (page == 1) listOf(person("one")) else listOf(person("one"), person("two")), 21, page, 20))
            }
        }
        val vm = model("canonical", data); runCurrent()
        vm.onAction(PublicProfileAction.OpenConnections(PublicProfileConnectionKind.Followers)); runCurrent()
        assertTrue(vm.state.value.hasMoreConnections)
        vm.onAction(PublicProfileAction.LoadMoreConnections); runCurrent()
        assertEquals(listOf("one", "two"), vm.state.value.connections.map { it.slug })
        assertFalse(vm.state.value.hasMoreConnections)
        vm.onAction(PublicProfileAction.OpenConnections(PublicProfileConnectionKind.Following)); runCurrent()
        assertEquals(PublicProfileConnectionKind.Following to 1, requests.last())
        assertEquals(listOf("one"), vm.state.value.connections.map { it.slug })
        vm.onAction(PublicProfileAction.CloseConnections); runCurrent()
        assertNull(vm.state.value.connectionKind)
    }

    @Test
    fun followingCountUsesServerTotalWithoutOpeningAConnectionList() = runTest(dispatcher) {
        val requests = mutableListOf<Triple<PublicProfileConnectionKind, Int, Int>>()
        val data = FakeData().apply {
            connectionsRequest = { _, kind, page, size ->
                requests += Triple(kind, page, size)
                Result.success(PublicProfileConnectionsPage(emptyList(), 57, page, size))
            }
        }
        val vm = model(data = data)
        runCurrent()
        assertEquals(57, vm.state.value.followingCount)
        assertEquals(listOf(Triple(PublicProfileConnectionKind.Following, 1, 1)), requests)
        assertNull(vm.state.value.connectionKind)
        assertTrue(vm.state.value.connections.isEmpty())
    }

    @Test
    fun failedFollowingCountRemainsUnknownWithoutFailingTheProfile() = runTest(dispatcher) {
        val data = FakeData().apply { connectionsRequest = { _, _, _, _ -> Result.failure(IllegalStateException("offline")) } }
        val vm = model(data = data)
        runCurrent()
        assertNull(vm.state.value.followingCount)
        assertNotNull(vm.state.value.profile)
        assertNull(vm.state.value.error)
        data.connectionsRequest = { _, _, page, size -> Result.success(PublicProfileConnectionsPage(emptyList(), 0, page, size)) }
        vm.onAction(PublicProfileAction.Refresh)
        runCurrent()
        assertEquals(0, vm.state.value.followingCount)
    }

    @Test
    fun lateFollowingCountCannotCrossAnAccountReplacement() = runTest(dispatcher) {
        val pending = CompletableDeferred<PublicProfileConnectionsPage>()
        val accounts = FakeAccounts("first", ownProfile("other"))
        val vm = model(data = delayedFirstCount(pending), accounts = accounts)
        try {
            runCurrent()
            accounts.signIn("second")
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
            pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1))
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
        } finally { pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1)) }
    }

    @Test
    fun aFollowingListPageSupersedesThePendingHeaderCount() = runTest(dispatcher) {
        val pending = CompletableDeferred<PublicProfileConnectionsPage>()
        val vm = model(data = delayedFirstCount(pending))
        try {
            runCurrent()
            vm.onAction(PublicProfileAction.OpenConnections(PublicProfileConnectionKind.Following))
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
            pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1))
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
        } finally { pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1)) }
    }

    @Test
    fun blockedProfilesDoNotFetchFollowingCounts() = runTest(dispatcher) {
        var countRequests = 0
        val data = FakeData().apply {
            profile = { Result.success(PublicProfile("blocked", "n", null, null, PublicProfileStats(0, 0, 0, 0),
                emptyList(), null, isBlockedByViewer = true)) }
            connectionsRequest = { _, _, page, size ->
                countRequests++
                Result.success(PublicProfileConnectionsPage(emptyList(), 7, page, size))
            }
        }
        val vm = model(data = data)
        runCurrent()
        assertEquals(0, countRequests)
        assertNull(vm.state.value.followingCount)
    }

    @Test
    fun returningToOwnProfileRefreshesCountWithoutReloadingProfileOrOpeningASheet() = runTest(dispatcher) {
        var profileRequests = 0
        var count = 1
        val data = FakeData().apply {
            profile = {
                profileRequests++
                Result.success(PublicProfile("canonical", "n", null, null, PublicProfileStats(0, 0, 0, 0), emptyList(), null))
            }
            connectionsRequest = { _, _, page, size -> Result.success(PublicProfileConnectionsPage(emptyList(), count, page, size)) }
        }
        val vm = model(data = data)
        runCurrent()
        count = 2
        vm.onAction(PublicProfileAction.RefreshOwnNumbers)
        runCurrent()
        assertEquals(2, vm.state.value.followingCount)
        assertEquals(1, profileRequests)
        assertNull(vm.state.value.connectionKind)
    }

    @Test
    fun returningReloadsTheOwnProfileSoANewCheckInReachesItsNumbers() = runTest(dispatcher) {
        val accounts = FakeAccounts("viewer", ownProfile("canonical"))
        val vm = model(accounts = accounts)
        runCurrent()
        accounts.load = { Result.success(ownProfile("canonical").copy(checkInCount = 7)) }
        vm.onAction(PublicProfileAction.RefreshOwnNumbers)
        runCurrent()
        assertEquals(7, accounts.cachedOwnProfile()?.checkInCount)
    }

    @Test
    fun returningReplacesAnOlderPendingHeaderCount() = runTest(dispatcher) {
        val pending = CompletableDeferred<PublicProfileConnectionsPage>()
        val vm = model(data = delayedFirstCount(pending))
        try {
            runCurrent()
            vm.onAction(PublicProfileAction.RefreshOwnNumbers)
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
            pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1))
            runCurrent()
            assertEquals(7, vm.state.value.followingCount)
        } finally { pending.complete(PublicProfileConnectionsPage(emptyList(), 99, 1, 1)) }
    }

    private fun delayedFirstCount(pending: CompletableDeferred<PublicProfileConnectionsPage>): FakeData {
        var first = true
        return FakeData().apply {
            connectionsRequest = { _, _, page, size ->
                if (first) {
                    first = false
                    withContext(NonCancellable) { Result.success(pending.await()) }
                } else Result.success(PublicProfileConnectionsPage(emptyList(), 7, page, size))
            }
        }
    }

    @Test
    fun unavailableProfileHasAnErrorWithoutInventingFallbackSections() = runTest(dispatcher) {
        val vm = model("missing", FakeData().apply { profile = { Result.failure(IllegalStateException("Missing")) } }); runCurrent()
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.profile)
        assertNotNull(vm.state.value.error)
        assertTrue(vm.state.value.checkIns.isEmpty())
    }

    @Test
    fun unavailableRefreshClearsPreviouslyVisibleProfileAndSections() = runTest(dispatcher) {
        val data = FakeData().apply {
            favorites = { Result.success(listOf(PublicProfileFavorite("drink:matcha", "Матча", PublicFavoriteKind.Drink, drinkSlug = "matcha"))) }
            checkIns = { _, _ -> Result.success(PublicProfileCheckInPage(listOf(checkIn("visible")), null)) }
        }
        val vm = model("canonical", data, FakeAccounts("owner", ownProfile("canonical"))); runCurrent()
        assertNotNull(vm.state.value.profile)
        assertTrue(vm.state.value.checkIns.isNotEmpty())
        assertTrue(vm.state.value.profile!!.favorites.isNotEmpty())
        data.profile = { Result.failure(PublicProfileUnavailable()) }
        vm.onAction(PublicProfileAction.Refresh); runCurrent()
        assertNull(vm.state.value.profile)
        assertTrue(vm.state.value.checkIns.isEmpty())
        assertTrue(vm.state.value.connections.isEmpty())
        assertEquals(PublicProfileError.Unavailable, vm.state.value.error)
    }

    @Test
    fun blockedAuthorHidesSectionsAndANewVisibilityRevisionReloadsThePage() = runTest(dispatcher) {
        val visibility = FakeVisibility()
        var checkInRequests = 0
        val data = FakeData().apply { checkIns = { _, _ -> checkInRequests++; Result.success(PublicProfileCheckInPage(listOf(checkIn("one")), null)) } }
        val vm = model("canonical", data, visibility = visibility); runCurrent()
        assertEquals(1, checkInRequests)
        assertTrue(vm.state.value.checkIns.isNotEmpty())
        data.profile = { Result.success(PublicProfile("canonical", "nickname", null, null, PublicProfileStats(2, 1, 0, 17), emptyList(), null, authorId = "author")) }
        visibility.publish(ProfileAuthorVisibilityState(revision = 2, blockedIds = setOf("author"))); runCurrent()
        assertTrue(vm.state.value.profile!!.isBlockedByViewer)
        assertTrue(vm.state.value.checkIns.isEmpty())
        assertTrue(vm.state.value.profile!!.favorites.isEmpty())
        assertNull(vm.state.value.profile!!.activity)
        assertFalse(vm.state.value.isFollowing)
        assertEquals(1, checkInRequests)
    }

    private fun checkIn(id: String) = PublicProfileCheckIn(id, null, "Дома", "Кофе", null, null, "", "2026-10-15", emptyList())
    private fun TestScope.toggleLike(vm: PublicProfileViewModel) {
        vm.onAction(PublicProfileAction.ToggleCheckInLike("one"))
        runCurrent()
    }
    private fun rows(vararg rows: PublicProfileCheckIn) = FakeData().apply {
        checkIns = { _, _ -> Result.success(PublicProfileCheckInPage(rows.toList(), null)) }
    }
    private fun person(slug: String) = PublicProfileConnection(slug, null, slug, "/users/$slug")
}

private fun ownProfile(slug: String, canonicalPath: String = "/users/$slug") =
    OwnProfile("nickname", "", null, null, 0, 0, 0, 0, ProfileAddress(slug, canonicalPath, 1, false))

private class FakeData : PublicProfileData, PublicCheckInsPort, ProfileCheckInLikes {
    var profile: suspend (String) -> Result<PublicProfile> = { Result.success(PublicProfile("canonical", "nickname", null, null, PublicProfileStats(2, 1, 0, 17), emptyList(), null)) }
    var favorites: suspend (String) -> Result<List<PublicProfileFavorite>> = { Result.success(emptyList()) }
    var activity: suspend (Int, Int) -> Result<PublicProfileActivity> = { year, month -> Result.success(PublicProfileActivity("$year-${month.toString().padStart(2, '0')}", emptySet())) }
    var checkIns: suspend (String, String?) -> Result<PublicProfileCheckInPage> = { _, _ -> Result.success(PublicProfileCheckInPage(emptyList(), null)) }
    var like: suspend (String, Boolean) -> Result<ProfileCheckInLike> = { _, _ -> error("Unexpected like") }
    override suspend fun setHelpful(id: String, helpful: Boolean) = like(id, helpful)
    var follow: suspend (String, Boolean) -> Result<PublicProfileFollowState> = { _, _ -> error("Unexpected follow") }
    var connections: suspend (PublicProfileConnectionKind, Int) -> Result<PublicProfileConnectionsPage> = { _, page -> Result.success(PublicProfileConnectionsPage(emptyList(), 0, page, 20)) }
    var connectionsRequest: suspend (String, PublicProfileConnectionKind, Int, Int) -> Result<PublicProfileConnectionsPage> =
        { _, kind, page, _ -> connections(kind, page) }
    override suspend fun getProfile(slug: String) = profile(slug)
    override suspend fun getFavorites(slug: String) = favorites(slug)
    override suspend fun getActivity(slug: String, year: Int, month: Int, timeZone: String) = activity(year, month)
    override suspend fun page(slug: String, cursor: String?) = checkIns(slug, cursor)
    override suspend fun setFollowing(slug: String, isFollowing: Boolean) = follow(slug, isFollowing)
    override suspend fun getConnections(slug: String, kind: PublicProfileConnectionKind, page: Int, pageSize: Int) = connectionsRequest(slug, kind, page, pageSize)
}

/** Account keys are plain user ids; [load] answers a profile request the way `getMe`/`refreshProfile` do: cache first unless forced. */
private class FakeAccounts(user: String? = null, own: OwnProfile? = null) : ProfileAccountPort {
    private val account = MutableStateFlow(user)
    private val cache = MutableStateFlow(own)
    private var sessionGeneration = 0
    private val scope = MutableStateFlow(user?.let { "0:$it" })
    var load: suspend () -> Result<OwnProfile> = { Result.success(ownProfile("other-user")) }
    fun signIn(user: String?) { sessionGeneration++; account.value = user; scope.value = cacheScope() }
    fun replaceSession() { sessionGeneration++; scope.value = cacheScope() }
    fun publish(value: OwnProfile?) { cache.value = value }
    override fun activeAccount() = account.value
    override fun cacheScope(): String? = account.value?.let { "$sessionGeneration:$it" }
    override fun observeCacheScope(): Flow<String?> = scope
    override fun observeActiveAccount(): Flow<String?> = account
    override fun cachedOwnProfile() = cache.value
    override fun observeOwnProfile(): Flow<OwnProfile?> = cache
    override suspend fun loadOwnProfile(forceRefresh: Boolean): Result<OwnProfile> {
        if (!forceRefresh) cache.value?.let { return Result.success(it) }
        return load().onSuccess { cache.value = it }
    }
}

private class FakeVisibility(initial: ProfileAuthorVisibilityState = ProfileAuthorVisibilityState()) : ProfileAuthorVisibility {
    private val state = MutableStateFlow(initial)
    fun publish(value: ProfileAuthorVisibilityState) { state.update { value } }
    override fun current() = state.value
    override fun observe(): Flow<ProfileAuthorVisibilityState> = state
}
