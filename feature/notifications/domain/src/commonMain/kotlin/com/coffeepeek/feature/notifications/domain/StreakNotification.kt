package com.coffeepeek.feature.notifications.domain

data class StreakSnapshot(val days: Int, val checkedInToday: Boolean, val localDate: String, val deadlineUnixSeconds: Long)

data class StreakRegistration(
    val platform: String, val timeZone: String, val language: String,
    val pushToStartToken: String?, val activityToken: String?, val activityDate: String?,
)
