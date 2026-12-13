package com.coffeepeek.feature.loyalty.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WalletAndAccessTest {
    private val available = WalletCoupon("coupon", "membership", CouponStatus.Available, true, 1000L)

    @Test
    fun walletUsesServerTimeAndRequiresExplicitPresentationPermission() = runTest {
        val wallet = WalletRepository { cursor ->
            assertEquals("next", cursor)
            Result.success(WalletPage(listOf(available), 999L, null))
        }
        val page = wallet.page("next").getOrThrow()
        val coupon = page.coupons.single()
        assertTrue(coupon.mayPresent(page.serverTimeMillis))
        assertFalse(coupon.copy(canPresent = false).mayPresent(page.serverTimeMillis))
        assertEquals(CouponStatus.Expired, coupon.statusAt(1000L))
        assertFalse(coupon.mayPresent(1000L))
    }

    @Test
    fun reservedCannotBeReleasedByTheClient() {
        val coupon = available.copy(status = CouponStatus.Reserved)
        assertEquals(CouponStatus.Reserved, coupon.statusAt(999L))
        assertFalse(coupon.mayPresent(999L))
        assertEquals(CouponStatus.Expired, coupon.statusAt(1000L))
        assertFalse(coupon.mayPresent(1000L))
    }

    @Test
    fun terminalStatusesSurviveExpiryAndConflictingCanPresent() {
        for (status in listOf(CouponStatus.Used, CouponStatus.Voided, CouponStatus.Expired)) {
            val coupon = available.copy(status = status)
            assertFalse(coupon.mayPresent(999L))
            assertEquals(status, coupon.statusAt(1001L))
        }
    }

    @Test
    fun staffNeedsTheSamePointGrantRevisionAndCapability() = runTest {
        val binding = PointBinding("business", "point", "grant", 2L)
        val access = WorkAccess(binding, setOf("quote", "confirm"))
        val repository = WorkAccessRepository { Result.success(listOf(access)) }
        val observed = repository.currentPoints().getOrThrow().single()
        assertTrue(observed.permits(binding, "confirm"))
        assertFalse(observed.permits(binding, "manage-program"))
        assertFalse(observed.permits(binding.copy(businessId = "other"), "confirm"))
        assertFalse(observed.permits(binding.copy(pointId = "other"), "confirm"))
        assertFalse(observed.permits(binding.copy(grantId = "other"), "confirm"))
        assertFalse(observed.permits(binding.copy(accessRevision = 1L), "confirm"))
    }
}
