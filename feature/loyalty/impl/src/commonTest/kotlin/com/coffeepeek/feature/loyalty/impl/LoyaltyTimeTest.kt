package com.coffeepeek.feature.loyalty.impl

import com.coffeepeek.feature.loyalty.impl.ui.loyaltyClock
import com.coffeepeek.feature.loyalty.impl.ui.loyaltyMoment
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.UtcOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class LoyaltyTimeTest {
    private val minsk = FixedOffsetTimeZone(UtcOffset(hours = 3))
    private val now = Instant.parse("2026-12-27T11:05:09Z")

    @Test fun timesAreLocalAndNameTheDayOnlyWhenItIsAnotherOne() {
        assertEquals("14:05:09", loyaltyClock(now, minsk))
        assertEquals("17:05", loyaltyMoment(Instant.parse("2026-12-27T14:05:09Z"), now, minsk))
        assertEquals("28.12 01:30", loyaltyMoment(Instant.parse("2026-12-27T22:30:00Z"), now, minsk))
    }
}
