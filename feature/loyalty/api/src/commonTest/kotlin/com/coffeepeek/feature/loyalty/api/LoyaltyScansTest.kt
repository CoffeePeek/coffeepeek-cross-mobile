package com.coffeepeek.feature.loyalty.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

class LoyaltyScansTest {
    private val time = TestTimeSource()
    private val scans = LoyaltyScans(time)

    @Test fun aCodeIsGivenOnlyToItsCafeUntilItIsUsed() {
        scans.offer(LoyaltyQrLink("Marks-Coffee", "secret"))
        assertNull(code("another"))
        assertEquals("secret", code("marks-coffee"))
        scans.used("another")
        assertEquals("secret", code("marks-coffee"))
        scans.used("marks-coffee")
        assertNull(scans.arrivals.value)
    }

    @Test fun signingInKeepsTheCodeButAForgottenOneIsDropped() {
        scans.offer(LoyaltyQrLink("marks", "secret"))
        time += 14.minutes
        assertEquals("secret", code("marks"))
        time += 1.minutes
        assertNull(code("marks"))
    }

    @Test fun theCodeNeverAppearsInText() {
        assertFalse(LoyaltyQrLink("marks", "secret").toString().contains("secret"))
    }

    private fun code(slug: String) = scans.arrivals.value?.codeFor(slug)
}
