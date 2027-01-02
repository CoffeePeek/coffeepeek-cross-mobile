package com.coffeepeek.feature.profile.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileAuthorVisibilityState
import com.coffeepeek.feature.profile.domain.ActivityLeaderboard
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import com.coffeepeek.feature.profile.impl.ui.model.LeaderboardAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val accounts = FakeProfileAccounts()
    private val data = Data()

    /** Answers wait for the test and ignore cancellation, as a response that is already on its way does. */
    private class Data : ActivityLeaderboardData {
        val asked = mutableListOf<Pair<LeaderboardPeriod, String?>>()
        val answers = mutableListOf<CompletableDeferred<Result<ActivityLeaderboard>>>()
        override suspend fun load(period: LeaderboardPeriod, city: String?): Result<ActivityLeaderboard> {
            asked += period to city
            val answer = CompletableDeferred<Result<ActivityLeaderboard>>().also { answers += it }
            return withContext(NonCancellable) { answer.await() }
        }
    }

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private fun model(city: String? = "Минск", visibility: ProfileAuthorVisibility = ProfileAuthorVisibility.None) =
        LeaderboardViewModel(city, data, accounts, visibility).also { store.put("leaderboard", it) }
    private fun person(slug: String, rank: Int = 1) = LeaderboardPerson(rank, slug, null, slug, 5)
    private fun board(vararg slugs: String, me: LeaderboardPerson? = null) =
        Result.success(ActivityLeaderboard(slugs.mapIndexed { index, slug -> person(slug, index + 1) }, me))

    @Test fun opensOnThisMonthInTheCityOfTheProfile() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        assertEquals(listOf<Pair<LeaderboardPeriod, String?>>(LeaderboardPeriod.Month to "Минск"), data.asked)
        assertTrue(model.state.value.isLoading)
        data.answers.single().complete(board("anna")); runCurrent()
        assertEquals(listOf("anna"), model.state.value.people?.map { it.slug })
        assertFalse(model.state.value.isLoading)
    }

    @Test fun withoutACityOnlyAllCitiesCanBeShown() = runTest(dispatcher) {
        val model = model(city = " ")
        runCurrent()
        model.onAction(LeaderboardAction.SelectCity(true)); runCurrent()
        assertNull(model.state.value.city)
        assertFalse(model.state.value.inCity)
        assertEquals(listOf<Pair<LeaderboardPeriod, String?>>(LeaderboardPeriod.Month to null), data.asked)
    }

    @Test fun aLateAnswerForThePreviousChoiceIsDropped() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        model.onAction(LeaderboardAction.SelectPeriod(LeaderboardPeriod.Week)); runCurrent()
        model.onAction(LeaderboardAction.SelectCity(false)); runCurrent()
        data.answers[2].complete(board("everywhere")); runCurrent()
        data.answers[0].complete(board("month"))
        data.answers[1].complete(Result.failure(IllegalStateException("offline"))); runCurrent()
        assertEquals(LeaderboardPeriod.Week to null, data.asked.last())
        assertEquals(listOf("everywhere"), model.state.value.people?.map { it.slug })
        assertFalse(model.state.value.failed)
    }

    @Test fun choosingTheSameFilterAsksNothing() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        model.onAction(LeaderboardAction.SelectPeriod(LeaderboardPeriod.Month))
        model.onAction(LeaderboardAction.SelectCity(true))
        model.onAction(LeaderboardAction.Retry); runCurrent()
        assertEquals(1, data.asked.size)
    }

    @Test fun aFailureIsNotAnEmptyListAndRetryAsksAgain() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        data.answers[0].complete(Result.failure(IllegalStateException("offline"))); runCurrent()
        assertTrue(model.state.value.failed)
        assertNull(model.state.value.people)
        model.onAction(LeaderboardAction.Retry); runCurrent()
        assertTrue(model.state.value.isLoading)
        data.answers[1].complete(board()); runCurrent()
        assertEquals(emptyList(), model.state.value.people)
        assertFalse(model.state.value.failed)
    }

    @Test fun theOwnRowIsPinnedOnlyOutsideTheList() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        data.answers[0].complete(board("anna", "me", me = person("me", 2))); runCurrent()
        assertEquals("me", model.state.value.mySlug)
        assertNull(model.state.value.pinnedMe)
        model.onAction(LeaderboardAction.SelectPeriod(LeaderboardPeriod.AllTime)); runCurrent()
        data.answers[1].complete(board("anna", me = person("me", 128))); runCurrent()
        assertEquals(128, model.state.value.pinnedMe?.rank)
    }

    @Test fun anotherAccountReloadsAndNeverSeesThePreviousOwnRow() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        data.answers[0].complete(board("anna", me = person("me", 128))); runCurrent()
        accounts.signIn("b"); runCurrent()
        assertNull(model.state.value.pinnedMe)
        assertTrue(model.state.value.isLoading)
        assertEquals(2, data.asked.size)
    }

    @Test fun aBlockedAuthorLeavesTheListWithoutMovingThePlaces() = runTest(dispatcher) {
        val blocked = MutableStateFlow(ProfileAuthorVisibilityState())
        val model = model(visibility = object : ProfileAuthorVisibility {
            override fun current() = blocked.value
            override fun observe() = blocked
        })
        runCurrent()
        data.answers[0].complete(board("anna", "petr")); runCurrent()
        blocked.value = ProfileAuthorVisibilityState(1, blockedSlugs = setOf("anna")); runCurrent()
        assertEquals(listOf(2), model.state.value.people?.map { it.rank })
        assertEquals(1, data.asked.size)
    }
}
