package com.coffeepeek.feature.checkinhistory.api

/** Current owner identity supplied by the profile; history does not fetch another account. */
data class ProfileHistoryAuthor(val name: String, val avatarUrl: String?)
