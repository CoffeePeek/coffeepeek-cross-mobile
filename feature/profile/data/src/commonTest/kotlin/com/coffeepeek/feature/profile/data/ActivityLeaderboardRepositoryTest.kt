package com.coffeepeek.feature.profile.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.profile.domain.ActivityLeaderboard
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityLeaderboardRepositoryTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun person(rank: Int, slug: String, actions: Int, avatar: String = "null") =
        """{"rank":$rank,"userName":"$slug","avatarUrl":$avatar,"address":{"slug":"$slug","canonicalPath":"/users/$slug","revision":1,"isAlias":false},"actions":$actions,"checkIns":$actions,"additions":0,"edits":0}"""

    @Test
    fun readsTheUnwrappedListWithSharedPlacesAndTheOwnRowOutsideIt(): Unit = runBlocking {
        val client = HttpClientFactory(MockEngine { request ->
            assertEquals("/api/v1/activity-leaderboard", request.url.encodedPath)
            assertEquals("month", request.url.parameters["period"])
            assertEquals("Минск", request.url.parameters["city"])
            respond("""{"period":"month","startsAtUtc":"2026-12-31T21:00:00Z","endsAtUtc":"2027-01-31T21:00:00Z","totalCount":140,"items":[
                ${person(1, "anna", 42, "\"/media/a.webp\"")},${person(1, "petr", 42)}],"me":${person(128, "me", 1)}}""", headers = json)
        }).api("https://api.coffeepeek.by")
        try {
            assertEquals(ActivityLeaderboard(
                listOf(LeaderboardPerson(1, "anna", "https://api.coffeepeek.by/media/a.webp", "anna", 42), LeaderboardPerson(1, "petr", null, "petr", 42)),
                LeaderboardPerson(128, "me", null, "me", 1),
            ), ActivityLeaderboardRepository(client).load(LeaderboardPeriod.Month, " Минск ").getOrThrow())
        } finally { client.close() }
    }

    @Test
    fun allCitiesAndAllTimeSendNoCityAndAcceptAnOpenPeriod(): Unit = runBlocking {
        val periods = mutableListOf<String?>()
        val client = HttpClientFactory(MockEngine { request ->
            periods += request.url.parameters["period"]
            assertNull(request.url.parameters["city"])
            respond("""{"period":"all","startsAtUtc":null,"endsAtUtc":null,"totalCount":0,"items":[],"me":null}""", headers = json)
        }).api("https://api.coffeepeek.by")
        try {
            val data = ActivityLeaderboardRepository(client)
            assertEquals(ActivityLeaderboard(emptyList(), null), data.load(LeaderboardPeriod.AllTime, null).getOrThrow())
            data.load(LeaderboardPeriod.Week, " ").getOrThrow()
            assertEquals(listOf<String?>("all", "week"), periods)
        } finally { client.close() }
    }

    @Test
    fun unavailableCountersAreAFailureAndNotAnEmptyList(): Unit = runBlocking {
        val client = HttpClientFactory(MockEngine { respond("{}", HttpStatusCode.ServiceUnavailable, json) }).api("https://api.coffeepeek.by")
        try {
            assertTrue(ActivityLeaderboardRepository(client).load(LeaderboardPeriod.Month, null).isFailure)
        } finally { client.close() }
    }
}
