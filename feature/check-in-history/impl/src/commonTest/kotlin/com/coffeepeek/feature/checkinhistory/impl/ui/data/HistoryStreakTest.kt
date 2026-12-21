package com.coffeepeek.feature.checkinhistory.impl.ui.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryStreakTest {
    @Test fun aStreakExtendedTodayEndsTodayAndCrossesMonths() {
        assertEquals(HistoryStreakRange("2026-11-28", "2026-12-02"), historyStreakRange("2026-12-02", 5, checkedInToday = true))
    }

    @Test fun aStreakNotYetExtendedTodayEndsYesterday() {
        val range = historyStreakRange("2026-12-21", 10, checkedInToday = false)
        assertEquals(HistoryStreakRange("2026-12-11", "2026-12-20"), range)
        assertEquals(false, "2026-12-21" in range!!)
    }

    @Test fun noStreakHasNoRange() {
        assertNull(historyStreakRange("2026-12-21", 0, checkedInToday = true))
    }
}
