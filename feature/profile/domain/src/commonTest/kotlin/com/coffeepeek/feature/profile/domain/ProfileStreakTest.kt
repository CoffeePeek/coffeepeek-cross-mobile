package com.coffeepeek.feature.profile.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class ProfileStreakTest {
    private val asked = mutableListOf<String>()

    private suspend fun weeks(today: String, vararg dates: String): Int = profileStreakWeeks(today) { year, month ->
        val prefix = "$year-${month.toString().padStart(2, '0')}"
        asked += prefix
        dates.filter { it.startsWith(prefix) }.map { it.takeLast(2).toInt() }.toSet()
    }

    @Test
    fun oneCheckInAWeekIsEnoughAcrossMonthsAndYears() = runTest {
        // 2027-01-01 is a Friday of the week that starts on 2026-12-28.
        assertEquals(4, weeks("2027-01-01", "2027-01-01", "2026-12-21", "2026-12-20", "2026-12-07", "2026-11-29"))
    }

    @Test
    fun currentWeekWithoutACheckInKeepsLastWeeksRunAlive() = runTest {
        assertEquals(2, weeks("2026-12-30", "2026-12-27", "2026-12-14"))
    }

    @Test
    fun aMissedWeekEndsTheRun() = runTest {
        assertEquals(1, weeks("2026-12-30", "2026-12-29", "2026-12-20"))
        assertEquals(0, weeks("2026-12-30", "2026-12-20"))
    }

    @Test
    fun checkInsDatedAfterTodayAreIgnoredAndOnlyNeededMonthsAreRead() = runTest {
        assertEquals(0, weeks("2026-12-16", "2026-12-17"))
        assertEquals(listOf("2026-12"), asked)
    }
}
