package com.coffeepeek.feature.profile.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The activity leaderboard opened from a profile. Caller owns navigation. No default arguments; see [PublicProfileEntry]. */
interface LeaderboardEntry {
    /** [city] belongs to the profile it was opened from; without one only the list of all cities is offered. */
    @Composable
    fun Content(
        city: String?,
        onBack: () -> Unit,
        onOpenUser: (slug: String, nickname: String, avatarUrl: String?) -> Unit,
        modifier: Modifier,
    )
}
