package com.coffeepeek.feature.profile.data

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.profile.domain.ActivityLeaderboard
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.serialization.Serializable

/** Reads the leaderboard over the shared client, so a signed-in person also gets their own row. */
fun createActivityLeaderboardData(client: HttpClient): ActivityLeaderboardData = ActivityLeaderboardRepository(client)

internal class ActivityLeaderboardRepository(private val client: HttpClient) : ActivityLeaderboardData {
    override suspend fun load(period: LeaderboardPeriod, city: String?): Result<ActivityLeaderboard> = requestResult {
        val response = client.get("/api/v1/activity-leaderboard") {
            expectSuccess = false
            parameter("period", period.wireName())
            city?.trim()?.takeIf(String::isNotEmpty)?.let { parameter("city", it) }
            header(HttpHeaders.CacheControl, "no-store")
        }
        response.requireSuccess("Couldn’t load leaderboard")
        val base = response.call.request.url
        val dto = response.body<LeaderboardDto>()
        ActivityLeaderboard(dto.items.map { it.toPerson(base) }, dto.me?.toPerson(base))
    }
}

private fun LeaderboardPeriod.wireName() = when (this) {
    LeaderboardPeriod.Week -> "week"
    LeaderboardPeriod.Month -> "month"
    LeaderboardPeriod.AllTime -> "all"
}

@Serializable private data class LeaderboardDto(val items: List<LeaderboardPersonDto>, val me: LeaderboardPersonDto? = null)
@Serializable private data class LeaderboardPersonDto(
    val rank: Int, val userName: String, val avatarUrl: String? = null, val address: LeaderboardAddressDto, val actions: Int,
) {
    fun toPerson(base: Url) = LeaderboardPerson(rank, userName.ifBlank { address.slug }, avatarUrl?.resolveAgainst(base), address.slug, actions)
}
@Serializable private data class LeaderboardAddressDto(val slug: String)
