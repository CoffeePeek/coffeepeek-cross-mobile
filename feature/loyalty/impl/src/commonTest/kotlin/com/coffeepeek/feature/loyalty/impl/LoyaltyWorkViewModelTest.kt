@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.feature.loyalty.impl

import com.coffeepeek.feature.loyalty.domain.*
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyShopQrViewModel
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyWorkViewModel
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopChoice
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.*
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LoyaltyWorkViewModelTest {
    private val work = FakeWork()
    private val choice = FakeChoice()

    @BeforeTest fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    @Test fun acceptingAnInvitationOpensTheQrOfThatCafe() = runTest {
        work.waiting += LoyaltyInvitation("i1", "Marks", Instant.parse("2027-01-03T10:00:00Z"))
        val model = LoyaltyWorkViewModel(work).also { it.onAction(LoyaltyWorkAction.Refresh) }
        advanceUntilIdle()
        assertFalse(model.state.value.worksAsBarista)
        model.onAction(LoyaltyWorkAction.Answer("i1", accept = true))
        model.onAction(LoyaltyWorkAction.Answer("i1", accept = true))
        advanceUntilIdle()
        assertEquals(listOf("i1 true"), work.answers)
        assertTrue(model.state.value.worksAsBarista)
        assertTrue(model.state.value.invitations.isEmpty())
        assertNull(model.state.value.answeringId)
    }

    @Test fun aWithdrawnInvitationDisappearsWithAnExplanation() = runTest {
        work.waiting += LoyaltyInvitation("i1", "Marks", Instant.parse("2027-01-03T10:00:00Z"))
        val model = LoyaltyWorkViewModel(work).also { it.onAction(LoyaltyWorkAction.Refresh) }
        advanceUntilIdle()
        work.waiting.clear()
        work.answerProblem = LoyaltyProblem.InvitationUnavailable
        model.onAction(LoyaltyWorkAction.Answer("i1", accept = true))
        advanceUntilIdle()
        assertTrue(model.state.value.invitations.isEmpty())
        assertEquals(LoyaltyProblem.InvitationUnavailable, model.state.value.problem)
    }

    @Test fun aLostConnectionKeepsTheAccessOnScreen() = runTest {
        work.cafes += shop("a")
        val model = LoyaltyWorkViewModel(work).also { it.onAction(LoyaltyWorkAction.Refresh) }
        advanceUntilIdle()
        work.offline = true
        model.onAction(LoyaltyWorkAction.Refresh)
        advanceUntilIdle()
        assertEquals(1, model.state.value.shops.size)
    }

    @Test fun theCodeChangesEveryMinuteAndStopsWithTheScreen() = runTest {
        work.cafes += shop("a")
        val model = qr()
        model.onAction(LoyaltyShopQrAction.Shown)
        settle()
        assertEquals("https://qr/a/1", model.state.value.url)
        advanceTimeBy(1.minutes)
        settle()
        assertEquals("https://qr/a/2", model.state.value.url)
        model.onAction(LoyaltyShopQrAction.Hidden)
        settle()
        assertNull(model.state.value.url)
        advanceTimeBy(5.minutes)
        settle()
        assertEquals(2, work.codes)
    }

    @Test fun anExpiredCodeIsNotShownAsValidOffline() = runTest {
        work.cafes += shop("a")
        val model = qr()
        model.onAction(LoyaltyShopQrAction.Shown)
        settle()
        work.offline = true
        advanceTimeBy(61.seconds)
        settle()
        assertEquals("https://qr/a/1", model.state.value.url)
        assertEquals(LoyaltyProblem.NoConnection, model.state.value.problem)
        advanceTimeBy(30.seconds)
        settle()
        assertNull(model.state.value.url)
        assertEquals(LoyaltyProblem.NoConnection, model.state.value.problem)
        work.offline = false
        advanceTimeBy(8.seconds)
        settle()
        assertEquals("https://qr/a/2", model.state.value.url)
        assertNull(model.state.value.problem)
        model.onAction(LoyaltyShopQrAction.Hidden)
        settle()
    }

    @Test fun aWithdrawnBaristaSeesNoCode() = runTest {
        work.cafes += shop("a")
        val model = qr()
        model.onAction(LoyaltyShopQrAction.Shown)
        settle()
        work.noAccess = true
        advanceTimeBy(61.seconds)
        settle()
        assertNull(model.state.value.url)
        assertEquals(LoyaltyProblem.NoAccess, model.state.value.problem)
        advanceUntilIdle()
        assertEquals(1, work.codes)
    }

    @Test fun onlyResultsOfThisScreenAreShown() = runTest {
        work.cafes += shop("a")
        work.visits += visit("old", work.serverTime - 10.seconds)
        val model = qr()
        model.onAction(LoyaltyShopQrAction.Shown)
        settle()
        work.visits.add(0, visit("new", work.serverTime + 2.seconds))
        advanceTimeBy(4.seconds)
        settle()
        assertEquals(listOf("new"), model.state.value.visits.map { it.id })
        model.onAction(LoyaltyShopQrAction.Hidden)
        settle()
    }

    @Test fun theChosenCafeIsRemembered() = runTest {
        work.cafes += listOf(shop("a"), shop("b"), shop("c"))
        choice.saved = "b"
        val model = qr()
        model.onAction(LoyaltyShopQrAction.Shown)
        settle()
        assertEquals("https://qr/b/1", model.state.value.url)
        model.onAction(LoyaltyShopQrAction.Choose("c"))
        settle()
        assertEquals("https://qr/c/2", model.state.value.url)
        assertEquals("c", choice.saved)
        model.onAction(LoyaltyShopQrAction.Choose("unknown"))
        settle()
        assertEquals("c", model.state.value.selectedShopId)
        model.onAction(LoyaltyShopQrAction.Hidden)
        settle()
    }

    private fun TestScope.qr() = LoyaltyShopQrViewModel(work, choice, testTimeSource)
    private fun TestScope.settle() { advanceTimeBy(1); runCurrent() }
    private fun shop(id: String) = LoyaltyWorkShop(id, "Cafe $id", LoyaltyWorkRole.Owner)
    private fun visit(id: String, at: Instant) = LoyaltyShownVisit(id, LoyaltyVisitResult.Stamp, LoyaltyDrink("d", "d", "Д", "D"),
        LoyaltyProgress(4, 6), LoyaltyBenefit(LoyaltyBenefitKind.FreeDrink, null), at)
}

private class FakeChoice : LoyaltyShopChoice {
    var saved: String? = null
    override suspend fun load() = saved
    override suspend fun save(shopId: String) { saved = shopId }
}

private class FakeWork : LoyaltyWorkRepository {
    val serverTime = Instant.parse("2026-12-27T10:00:00Z")
    val cafes = mutableListOf<LoyaltyWorkShop>()
    val waiting = mutableListOf<LoyaltyInvitation>()
    val answers = mutableListOf<String>()
    val visits = mutableListOf<LoyaltyShownVisit>()
    var answerProblem: LoyaltyProblem? = null
    var offline = false
    var noAccess = false
    var codes = 0

    override suspend fun shops() = reply { cafes.toList() }
    override suspend fun invitations() = reply { waiting.toList() }
    override suspend fun answer(invitationId: String, accept: Boolean): Result<List<LoyaltyInvitation>> {
        answers += "$invitationId $accept"
        answerProblem?.let { return Result.failure(LoyaltyFailure(it)) }
        waiting.removeAll { it.id == invitationId }
        if (accept) cafes += LoyaltyWorkShop("new", "Marks", LoyaltyWorkRole.Barista)
        return reply { waiting.toList() }
    }
    override suspend fun shopQr(shopId: String): Result<LoyaltyShopQr> =
        if (noAccess) Result.failure(LoyaltyFailure(LoyaltyProblem.NoAccess))
        else reply { LoyaltyShopQr("Cafe", "https://qr/$shopId/${++codes}", 60.seconds, 90.seconds, serverTime) }
    override suspend fun shownVisits(shopId: String) = reply { visits.toList() }

    private fun <T> reply(value: () -> T): Result<T> = if (offline) lost() else Result.success(value())
}
