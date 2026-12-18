package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.admin.sandbox.backend.TrialAction.*
import com.coffeepeek.feature.loyalty.domain.OrderState
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** No Compose or real account. Exercise the same station, KMP session and mock routes as the Sandbox. */
class SandboxStaffStationTest {
    private var now = 0L
    private val station = SandboxStaffStation { now }
    private val shown get() = station.state.value

    private suspend fun send(vararg actions: TrialAction) {
        for (action in actions) station.dispatch(shown, action)
    }

    private fun trial(block: suspend () -> Unit) = runTest {
        try {
            block()
        } finally {
            station.close()
        }
    }

    @Test fun noOrderBeforePointQrAndQuote() = trial {
        send(AccrualQr, Add, ConfirmPaid, Quote)
        assertEquals(TrialStep.Point, shown.step)
        send(Centre, ChangePoint, East, AccrualQr, UseReward, ConfirmPaid)
        assertEquals(TrialStep.Basket, shown.step)
        assertEquals(TrialBenefit.None, shown.benefit)
        assertTrue(station.calls.isEmpty())
        send(Quote)
        assertEquals(TrialQuote(1, 300_000, 1, 0, 1, 1), shown.quote)
        assertNull(shown.receipt)
        send(ConfirmPaid)
        assertEquals(OrderState.Committed, shown.receipt)
    }

    @Test fun earnedRewardCannotFundItselfOrGiveAStamp() = trial {
        send(Centre, AccrualQr, Add, UseReward, Remove)
        assertEquals(TrialBenefit.None, shown.benefit)
        send(Add, UseReward, Quote)
        assertEquals(TrialBenefit.EarnedReward, shown.benefit)
        assertEquals(TrialQuote(1, 300_000, 1, 0, 0, 1), shown.quote)
    }

    @Test fun existingCouponUsesRedeemQrAndDoesNotStack() = trial {
        send(Centre, RedeemQr, Remove, Quote)
        assertEquals(TrialQuote(1, 300_000, 0, 4, 0, 0), shown.quote)
        send(CancelUnpaid, NextGuest, East, RedeemQr, Add, UseReward, Quote)
        assertEquals(TrialBenefit.DiscountCoupon, shown.benefit)
        assertEquals(TrialQuote(2, 300_000, 1, 0, 1, 2), shown.quote)
    }

    @Test fun lostReplyRequiresReadOfExactOriginalNoSecondPayment() = trial {
        send(East, AccrualQr, Add, Quote, DropReply, ConfirmPaid)
        assertEquals(TrialStep.Unknown, shown.step)
        assertNull(shown.receipt)
        send(ConfirmPaid, NextGuest, CancelUnpaid, ChangeQr, Quote, Retry)
        assertEquals(2, station.calls.size)
        val original = station.calls.last().removePrefix("POST ").removeSuffix("/confirm")
        send(ReadOriginal, ReadOriginal)
        assertEquals("GET $original", station.calls.last())
        assertEquals(3, station.calls.size)
        assertEquals(OrderState.Committed, shown.receipt)
    }

    @Test fun lostCancellationMustBeObservedBeforeNextGuest() = trial {
        send(Centre, RedeemQr, Quote, DropReply, CancelUnpaid, NextGuest)
        assertEquals(TrialStep.Unknown, shown.step)
        send(ReadOriginal)
        assertEquals(OrderState.Cancelled, shown.receipt)
        send(NextGuest)
        assertEquals(2, shown.number)
        assertEquals(TrialStep.Point, shown.step)
        assertNull(shown.quote)
    }

    @Test fun nextGuestKeepsTheStaffLoginAndNeverRepeatsThePreviousDecision() = trial {
        send(Centre, AccrualQr, Add, Quote, DropReply, ConfirmPaid, ReadOriginal)
        assertEquals(OrderState.Committed, shown.receipt)
        val firstCalls = station.calls
        val terminal = shown
        send(NextGuest, East, RedeemQr, Quote)
        assertEquals(2, shown.quote?.orderId)
        assertEquals(firstCalls + "POST /api/loyalty/work/orders/quotes", station.calls)
        station.dispatch(terminal, ConfirmPaid)
        send(CancelUnpaid)
        assertEquals(OrderState.Cancelled, shown.receipt)
        assertEquals(1, station.calls.count { it.endsWith("/confirm") })
    }

    @Test fun delayedTapAndConcurrentSubmissionsAreIgnored() = trial {
        send(East, AccrualQr)
        val basket = shown
        runTestPair(station, basket, Quote)
        val hold = shown
        station.dispatch(basket, Quote)
        send(Add, ChangePoint, ChangeQr, Quote)
        assertSame(hold, shown)
        runTestPair(station, hold, ConfirmPaid)
        station.dispatch(hold, CancelUnpaid)
        assertEquals(OrderState.Committed, shown.receipt)
        assertEquals(2, station.calls.size)
    }

    @Test fun expiredPaidReservationIsNeverReplaced() = trial {
        send(Centre, AccrualQr, Quote)
        now = 300_000
        assertEquals(0, shown.quote?.secondsLeft(now))
        send(ConfirmPaid, NextGuest, Quote)
        assertEquals(OrderState.ReviewRequired, shown.receipt)
        assertEquals(2, station.calls.size)
    }

    @Test fun explicitUnpaidExpiryCanStartAgain() = trial {
        send(Centre, RedeemQr)
        repeat(8) { send(Add) }
        assertEquals(5, shown.count)
        send(Quote)
        now = 300_000
        send(CancelUnpaid)
        assertEquals(OrderState.Expired, shown.receipt)
        send(NextGuest)
        assertEquals(TrialStep.Point, shown.step)
    }

    private suspend fun runTestPair(station: SandboxStaffStation, state: StaffTrial, action: TrialAction) {
        kotlinx.coroutines.coroutineScope {
            val first = async { station.dispatch(state, action) }
            val second = async { station.dispatch(state, action) }
            first.await()
            second.await()
        }
    }
}
