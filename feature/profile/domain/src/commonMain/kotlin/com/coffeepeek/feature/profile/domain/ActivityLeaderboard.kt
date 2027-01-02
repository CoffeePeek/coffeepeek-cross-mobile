package com.coffeepeek.feature.profile.domain

/** A week starts on Monday; the server counts every period in Minsk time. */
enum class LeaderboardPeriod { Week, Month, AllTime }

/** [actions] are public check-ins, added shops and roasters, and accepted edits. Equal numbers share one [rank]. */
data class LeaderboardPerson(
    val rank: Int,
    val userName: String,
    val avatarUrl: String?,
    val slug: String,
    val actions: Int,
)

/** [people] are the first places only; [me] is the signed-in person's own row even when it is further down. */
data class ActivityLeaderboard(val people: List<LeaderboardPerson>, val me: LeaderboardPerson?)

interface ActivityLeaderboardData {
    /** A null [city] asks for every city at once. */
    suspend fun load(period: LeaderboardPeriod, city: String?): Result<ActivityLeaderboard>
}
