package com.coffeepeek.feature.checkinhistory.api

/** The signed-in account's current check-in streak, supplied by application composition. */
data class ProfileHistoryStreak(val days: Int, val checkedInToday: Boolean)
