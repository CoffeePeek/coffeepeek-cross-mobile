package com.coffeepeek.feature.profile.domain

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

private const val FirstActivityYear = 2000

/**
 * Weeks in a row, Monday first, with at least one check-in. A current week without one yet does not break the run:
 * it stays alive until Sunday ends. [activeDays] reads one month and is asked only for months the run reaches.
 */
suspend fun profileStreakWeeks(today: String, activeDays: suspend (year: Int, month: Int) -> Set<Int>): Int {
    val end = LocalDate.parse(today)
    val months = mutableMapOf<Pair<Int, Int>, Set<Int>>()
    suspend fun isActive(date: LocalDate): Boolean {
        val month = date.year to date.month.number
        return date.day in months.getOrPut(month) { activeDays(month.first, month.second) }
    }
    suspend fun isActiveWeek(monday: LocalDate) =
        (6 downTo 0).map { monday.plus(it, DateTimeUnit.DAY) }.any { it <= end && isActive(it) }
    var monday = end.minus(end.dayOfWeek.ordinal, DateTimeUnit.DAY)
    var weeks = if (isActiveWeek(monday)) 1 else 0
    while (monday.year > FirstActivityYear) {
        monday = monday.minus(1, DateTimeUnit.WEEK)
        if (!isActiveWeek(monday)) break
        weeks++
    }
    return weeks
}

/** The server has no weekly streak yet, so it is counted from the public monthly activity of the same profile. */
suspend fun PublicProfileData.streakWeeks(slug: String, today: String): Result<Int> = try {
    Result.success(profileStreakWeeks(today) { year, month -> getActivity(slug, year, month).getOrThrow().activeDays })
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}
