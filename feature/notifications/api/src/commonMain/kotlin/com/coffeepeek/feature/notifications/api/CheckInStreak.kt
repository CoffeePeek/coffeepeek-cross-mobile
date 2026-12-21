package com.coffeepeek.feature.notifications.api

data class CheckInStreak(
    val days: Int,
    val checkedInToday: Boolean,
    val localDate: String,
    val deadlineUnixSeconds: Long,
)

/** Platform capabilities and calendar context, scoped to this push installation. */
data class StreakDeviceContext(
    val platform: String,
    val timeZone: String,
    val language: String,
    val pushToStartToken: String? = null,
    val activityToken: String? = null,
    val activityDate: String? = null,
)
