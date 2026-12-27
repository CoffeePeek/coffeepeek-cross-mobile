package com.coffeepeek.feature.loyalty.impl

import com.coffeepeek.feature.loyalty.domain.*
import com.coffeepeek.feature.loyalty.impl.ui.*
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrState
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitState
import kotlin.test.*
import kotlin.time.Instant

class LoyaltyTextsTest {
    private val now = Instant.fromEpochSeconds(1_800_000_000)
    private val latte = LoyaltyDrink("latte", "latte", "Латте", "Latte")
    private val free = LoyaltyBenefit(LoyaltyBenefitKind.FreeDrink, null)
    private val everyTenth = LoyaltyBenefit(LoyaltyBenefitKind.DrinkDiscount, 30)
    private val permanent = LoyaltyBenefit(LoyaltyBenefitKind.PermanentDiscount, 10)

    @Test fun theGiftIsCountedInTheRound() {
        assertText("loyalty_progress", listOf("2", "7"), offer().title())
        assertText("loyalty_received_stamp", listOf("3", "7"), receipt(LoyaltyVisitResult.Stamp, free).title())
    }

    @Test fun theBenefitIsNamedBeforeAndAfterTheTap() {
        fun due(benefit: LoyaltyBenefit) = offer(result = LoyaltyVisitResult.Benefit, benefit = benefit)
        assertText("loyalty_next_free", emptyList(), due(free).title())
        assertText("loyalty_get_free", emptyList(), due(free).claim())
        assertText("loyalty_received_free", emptyList(), receipt(LoyaltyVisitResult.Benefit, free).title())
        assertText("loyalty_next_discount", listOf("30"), due(everyTenth).title())
        assertText("loyalty_get_discount", listOf("30"), due(everyTenth).claim())
        assertText("loyalty_permanent_discount", listOf("10"), due(permanent).title())
        assertText("loyalty_received_discount", listOf("10"), receipt(LoyaltyVisitResult.Benefit, permanent).title())
        assertText("loyalty_get_stamp", emptyList(), offer().claim())
    }

    @Test fun everyClosedStateSaysWhy() {
        assertNull(offer().explanation(now))
        LoyaltyVisitStatus.entries.filter { it != LoyaltyVisitStatus.Ready }.forEach {
            assertNotNull(offer(status = it).explanation(now), it.name)
        }
        val limit = assertNotNull(offer(status = LoyaltyVisitStatus.LimitActive).explanation(now))
        assertTrue(limit.args.single().isNotBlank())
    }

    @Test fun aScanIsOfferedOnlyWhereItHelps() {
        fun key(status: LoyaltyVisitStatus) = LoyaltyVisitState(offer = offer(status)).scanText()?.resource?.key
        assertEquals("loyalty_scan", key(LoyaltyVisitStatus.ScanRequired))
        assertEquals("loyalty_scan_again", key(LoyaltyVisitStatus.CodeExpired))
        assertEquals("loyalty_scan_again", key(LoyaltyVisitStatus.PrintedQrOff))
        assertNull(key(LoyaltyVisitStatus.Ready))
        assertNull(key(LoyaltyVisitStatus.LimitActive))
        assertNull(key(LoyaltyVisitStatus.Paused))
    }

    @Test fun aLostAnswerAsksToRepeatTheSameDrinkInsteadOfScanning() {
        val lost = LoyaltyVisitState(offer = offer(), undecided = true, problem = LoyaltyProblem.NoConnection)
        assertTrue(lost.canRetry)
        assertNull(lost.scanText())
        assertText("loyalty_undecided", emptyList(), assertNotNull(lost.problemText()))
        assertFalse(LoyaltyVisitState(offer = offer(), problem = LoyaltyProblem.DrinkNotEligible).canRetry)
    }

    @Test fun anOldQrIsNeverDescribedAsWorking() {
        fun key(url: String?, problem: LoyaltyProblem?) = LoyaltyShopQrState(url = url, problem = problem).statusText().resource.key
        assertEquals("loyalty_qr_loading", key(null, null))
        assertEquals("loyalty_qr_hint", key("url", null))
        assertEquals("loyalty_qr_stale", key("url", LoyaltyProblem.NoConnection))
        assertEquals("loyalty_qr_offline", key(null, LoyaltyProblem.NoConnection))
        assertEquals("loyalty_qr_no_access", key(null, LoyaltyProblem.NoAccess))
    }

    private fun assertText(key: String, args: List<String>, actual: LoyaltyText) {
        assertEquals(key, actual.resource.key)
        assertEquals(args, actual.args)
    }

    private fun offer(
        status: LoyaltyVisitStatus = LoyaltyVisitStatus.Ready,
        result: LoyaltyVisitResult = LoyaltyVisitResult.Stamp,
        benefit: LoyaltyBenefit = free,
    ) = LoyaltyVisitOffer("id", "Marks", status, LoyaltyProgress(2, 6), result, benefit, listOf(latte), "latte", "token", now, now)

    private fun receipt(result: LoyaltyVisitResult, benefit: LoyaltyBenefit) =
        LoyaltyVisitReceipt("id", "Marks", result, latte, LoyaltyProgress(3, 6), false, benefit, now, null)
}
