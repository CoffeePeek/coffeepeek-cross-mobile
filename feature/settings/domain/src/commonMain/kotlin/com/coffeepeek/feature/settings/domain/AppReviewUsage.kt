package com.coffeepeek.feature.settings.domain

import kotlin.time.Duration.Companion.days

/** Installation-local history. A store request may or may not display a review sheet. */
data class AppReviewUsage(
    val firstUsedAt: Long,
    val lastActiveDay: Long,
    val activeDays: Int,
    val lastRequestedAt: Long = 0,
    val checkIns: Int = 0,
) {
    fun recordUse(now: Long): AppReviewUsage {
        val day = now / Day
        if (day <= lastActiveDay || activeDays >= MinimumActiveDays) return this
        return copy(lastActiveDay = day, activeDays = activeDays + 1)
    }

    /** A check-in the server accepted. Counting stops once it can no longer change the answer. */
    fun recordCheckIn(): AppReviewUsage = if (checkIns >= MinimumCheckIns) this else copy(checkIns = checkIns + 1)

    /** Someone who saved a second check-in knows the app already; everyone else needs days of use first. */
    fun canRequest(now: Long): Boolean =
        (checkIns >= MinimumCheckIns || usedLongEnough(now)) &&
            (lastRequestedAt == 0L || now - lastRequestedAt >= Cooldown)

    private fun usedLongEnough(now: Long): Boolean = activeDays >= MinimumActiveDays && now - firstUsedAt >= MinimumAge

    companion object {
        fun firstUse(now: Long): AppReviewUsage = AppReviewUsage(now, now / Day, activeDays = 1)

        private const val MinimumActiveDays = 3
        private const val MinimumCheckIns = 2
        private val Day = 1.days.inWholeSeconds
        private val MinimumAge = 3.days.inWholeSeconds
        private val Cooldown = 30.days.inWholeSeconds
    }
}
