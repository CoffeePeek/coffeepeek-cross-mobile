@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.feature.loyalty.impl

import com.coffeepeek.feature.loyalty.api.LoyaltyQrLink
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import com.coffeepeek.feature.loyalty.domain.*
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitShop
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitViewModel
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlin.test.*
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LoyaltyVisitViewModelTest {
    private val visits = FakeVisits()
    private val scans = LoyaltyScans()
    private var requests = 0

    @BeforeTest fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model() = LoyaltyVisitViewModel(
        LoyaltyVisitShop("marks") { text -> text.split('/').takeIf { it.size == 2 }?.let { LoyaltyQrLink(it[0], it[1]) } },
        visits, scans, { phoneClock + testScheduler.currentTime.milliseconds }) { "request-${++requests}" }

    @Test fun aCafeWithoutAProgramShowsNothing() = runTest {
        visits.offers += Result.success(null)
        val model = model()
        runCurrent()
        assertEquals(listOf<String?>(null), visits.codes)
        assertFalse(model.state.value.visible)
    }

    @Test fun aFailedBackgroundReadShowsNothingButAFailedScanCanBeRepeated() = runTest {
        visits.offers += lost()
        val model = model()
        runCurrent()
        assertFalse(model.state.value.visible)
        visits.offers += lost()
        model.onAction(LoyaltyVisitAction.Scanned("marks/code"))
        runCurrent()
        assertEquals(LoyaltyProblem.NoConnection, model.state.value.problem)
        visits.offers += Result.success(offer())
        model.onAction(LoyaltyVisitAction.Retry)
        runCurrent()
        assertEquals(listOf(null, "code", "code"), visits.codes)
        assertTrue(model.state.value.canConfirm)
    }

    @Test fun theCodeFromTheLinkIsUsedAndOneTapGivesOneStamp() = runTest {
        scans.offer(LoyaltyQrLink("marks", "code"))
        visits.offers += Result.success(offer())
        visits.receipts += Result.success(receipt())
        val model = model()
        runCurrent()
        assertEquals(listOf<String?>("code"), visits.codes)
        assertEquals("latte", model.state.value.selectedDrinkId)
        model.onAction(LoyaltyVisitAction.Confirm)
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals(listOf("request-1 latte token"), visits.confirmed)
        assertEquals(4, model.state.value.receipt?.progress?.stamps)
        assertEquals(LoyaltyVisitEvent.DrinkConfirmed("latte"), model.events.first())
    }

    @Test fun aLinkOpenedWhileTheCheckInIsOnScreenIsPickedUp() = runTest {
        visits.offers += Result.success(offer(LoyaltyVisitStatus.ScanRequired))
        val model = model()
        runCurrent()
        assertFalse(model.state.value.canConfirm)
        visits.offers += Result.success(offer())
        scans.offer(LoyaltyQrLink("marks", "code"))
        runCurrent()
        assertTrue(model.state.value.canConfirm)
        scans.offer(LoyaltyQrLink("another", "code"))
        runCurrent()
        assertEquals(2, visits.codes.size)
    }

    /** Opening the link again closes the old check-in, which has already seen the code. */
    @Test fun theCodeReachesTheCheckInOpenedByTheSameLink() = runTest {
        ready()
        visits.offers += Result.success(offer())
        val reopened = model()
        runCurrent()
        assertTrue(reopened.state.value.canConfirm)
        visits.receipts += Result.success(receipt())
        reopened.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertNull(scans.arrivals.value)
    }

    @Test fun aLostAnswerRepeatsTheSameRequestWithTheSameDrink() = runTest {
        val model = ready()
        visits.receipts += lost()
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertTrue(model.state.value.undecided)
        model.onAction(LoyaltyVisitAction.ChooseDrink("raf"))
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.Retry)
        runCurrent()
        assertEquals(listOf("request-1 latte token", "request-1 latte token"), visits.confirmed)
        assertNotNull(model.state.value.receipt)
    }

    @Test fun aNewScanFirstSettlesTheDrinkWithoutAnAnswer() = runTest {
        val model = ready()
        visits.receipts += lost()
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.Scanned("marks/next"))
        runCurrent()
        assertNotNull(model.state.value.receipt)
        assertEquals(listOf<String?>("code"), visits.codes)
    }

    @Test fun anExpiredCodeAsksForANewScanAndANewRequest() = runTest {
        val model = ready()
        visits.receipts += Result.failure(LoyaltyFailure(LoyaltyProblem.CodeExpired))
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals(LoyaltyVisitStatus.CodeExpired, model.state.value.offer?.status)
        assertFalse(model.state.value.canConfirm)
        visits.offers += Result.success(offer())
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.Scanned("marks/next"))
        runCurrent()
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals("request-2 latte token", visits.confirmed.last())
    }

    @Test fun theLimitShowsWhenTheNextStampIsPossible() = runTest {
        val model = ready()
        visits.receipts += Result.failure(LoyaltyFailure(LoyaltyProblem.LimitActive))
        visits.offers += Result.success(offer(LoyaltyVisitStatus.LimitActive))
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals(LoyaltyVisitStatus.LimitActive, model.state.value.offer?.status)
        assertEquals(Instant.parse("2026-12-27T13:00:00Z"), model.state.value.offer?.nextVisitAt)
        assertNull(visits.codes.last())
        assertNull(model.state.value.problem)
    }

    @Test fun anotherDrinkAfterARefusalIsANewRequest() = runTest {
        val model = ready()
        visits.receipts += Result.failure(LoyaltyFailure(LoyaltyProblem.DrinkNotEligible))
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals(LoyaltyProblem.DrinkNotEligible, model.state.value.problem)
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.ChooseDrink("raf"))
        runCurrent()
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        assertEquals("request-2 raf token", visits.confirmed.last())
    }

    @Test fun foreignCodesDoNotReachTheServer() = runTest {
        val model = ready()
        model.onAction(LoyaltyVisitAction.Scanned("wifi password"))
        runCurrent()
        assertEquals(LoyaltyProblem.WrongQr, model.state.value.problem)
        model.onAction(LoyaltyVisitAction.Scanned("another/code"))
        assertEquals("another/code", assertIs<LoyaltyVisitEvent.OpenLink>(model.events.first()).link)
        assertEquals(1, visits.codes.size)
    }

    @Test fun theReceiptStaysWhenTheSameCodeIsScannedAgain() = runTest {
        val model = ready()
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.Confirm)
        runCurrent()
        visits.offers += Result.success(offer(LoyaltyVisitStatus.LimitActive))
        model.onAction(LoyaltyVisitAction.Scanned("marks/code"))
        runCurrent()
        assertNotNull(model.state.value.receipt)
    }

    @Test fun theClockRunsOnServerTime() = runTest {
        visits.offers += Result.success(offer())
        val model = model()
        runCurrent()
        advanceTimeBy(5.seconds)
        assertEquals(Instant.parse("2026-12-27T10:00:05Z"), model.serverNow())
    }

    @Test fun theReceiptCannotBeShownAllDay() = runTest {
        val model = ready()
        visits.receipts += Result.success(receipt())
        model.onAction(LoyaltyVisitAction.Confirm)
        advanceTimeBy(9.minutes)
        assertNotNull(model.state.value.receipt)
        visits.offers += Result.success(offer(LoyaltyVisitStatus.LimitActive))
        advanceTimeBy(2.minutes)
        assertNull(model.state.value.receipt)
        assertEquals(LoyaltyVisitStatus.LimitActive, model.state.value.offer?.status)
    }

    @Test fun aPausedProgramIsMentionedOnlyToAGuestWhoScanned() = runTest {
        visits.offers += Result.success(offer(LoyaltyVisitStatus.Paused))
        val model = model()
        runCurrent()
        assertFalse(model.state.value.visible)
        visits.offers += Result.success(offer(LoyaltyVisitStatus.Paused))
        model.onAction(LoyaltyVisitAction.Scanned("marks/code"))
        runCurrent()
        assertEquals(LoyaltyVisitStatus.Paused, model.state.value.offer?.status)
    }

    private fun TestScope.ready(): LoyaltyVisitViewModel {
        scans.offer(LoyaltyQrLink("marks", "code"))
        visits.offers += Result.success(offer())
        return model().also { runCurrent() }
    }
}

internal fun <T> lost(): Result<T> = Result.failure(LoyaltyFailure(LoyaltyProblem.NoConnection, undecided = true))

private val drinks = listOf(LoyaltyDrink("latte", "latte", "Латте", "Latte"), LoyaltyDrink("raf", "raf", "Раф", "Raf"))
private val free = LoyaltyBenefit(LoyaltyBenefitKind.FreeDrink, null)
/** The phone is two hours behind the server. */
private val phoneClock = Instant.parse("2026-12-27T10:00:00Z") - 2.hours
private val serverTime = Instant.parse("2026-12-27T10:00:00Z")

private fun offer(status: LoyaltyVisitStatus = LoyaltyVisitStatus.Ready) = LoyaltyVisitOffer("shop", "Marks", status, LoyaltyProgress(3, 6),
    LoyaltyVisitResult.Stamp, free, drinks, "latte", "token".takeIf { status == LoyaltyVisitStatus.Ready },
    Instant.parse("2026-12-27T13:00:00Z").takeIf { status == LoyaltyVisitStatus.LimitActive }, serverTime)

private fun receipt() = LoyaltyVisitReceipt("v1", "Marks", LoyaltyVisitResult.Stamp, drinks[0], LoyaltyProgress(4, 6), false, free, serverTime, null)

private class FakeVisits : LoyaltyVisitRepository {
    val offers = ArrayDeque<Result<LoyaltyVisitOffer?>>()
    val receipts = ArrayDeque<Result<LoyaltyVisitReceipt>>()
    val codes = mutableListOf<String?>()
    val confirmed = mutableListOf<String>()

    /** `runTest` finishes the ten minutes of a receipt after the test body, so the last read may have no prepared answer. */
    override suspend fun scan(shopSlug: String, code: String?): Result<LoyaltyVisitOffer?> {
        codes += code
        return offers.removeFirstOrNull() ?: Result.success(null)
    }
    override suspend fun confirm(requestId: String, shopId: String, drinkId: String, visitToken: String): Result<LoyaltyVisitReceipt> {
        assertEquals("shop", shopId)
        confirmed += "$requestId $drinkId $visitToken"
        return receipts.removeFirst()
    }
}
