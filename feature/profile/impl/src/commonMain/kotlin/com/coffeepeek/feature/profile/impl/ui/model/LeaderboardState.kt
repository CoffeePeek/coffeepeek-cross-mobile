package com.coffeepeek.feature.profile.impl.ui.model

import com.coffeepeek.feature.profile.api.ProfileAuthorVisibilityState
import com.coffeepeek.feature.profile.domain.ActivityLeaderboard
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod

/** [board] always belongs to the chosen city and period; it is null while they load or after a failure. */
internal data class LeaderboardState(
    val city: String? = null,
    val inCity: Boolean = city != null,
    val period: LeaderboardPeriod = LeaderboardPeriod.Month,
    val board: ActivityLeaderboard? = null,
    val failed: Boolean = false,
    val visibility: ProfileAuthorVisibilityState = ProfileAuthorVisibilityState(),
) {
    val isLoading = board == null && !failed
    /** Places stay as the server gave them, so a hidden author leaves a gap. */
    val people = board?.people?.filterNot { visibility.hides(null, it.slug) }
    val mySlug = board?.me?.slug
    /** The signed-in person's row when the list itself does not reach it. */
    val pinnedMe = board?.me?.takeIf { me -> people.orEmpty().none { it.slug == me.slug } }
}

internal sealed interface LeaderboardAction {
    data class SelectCity(val inCity: Boolean) : LeaderboardAction
    data class SelectPeriod(val period: LeaderboardPeriod) : LeaderboardAction
    data object Retry : LeaderboardAction
}
