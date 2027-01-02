package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.community.data.repository.createCommunityRepository
import com.coffeepeek.feature.discovery.data.repository.createDiscoveryRepository
import com.coffeepeek.feature.discovery.domain.model.DiscoveryCriteria
import com.coffeepeek.feature.discovery.domain.model.MapBounds
import com.coffeepeek.feature.profile.data.createActivityLeaderboardData
import com.coffeepeek.feature.profile.data.createPublicProfileData
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.shop.data.repository.createShopDetailsRepository
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.test.runTest
import java.io.File
import java.time.LocalDate
import kotlin.test.*

/** The full set that the installed Sandbox shows; every other test keeps the small one. */
class SandboxCityTest {
    private fun city(block: suspend (SandboxBackend) -> Unit) = runTest {
        val backend = SandboxBackend(byteArrayOf(1), today = LocalDate.parse("2026-12-28"), wholeCity = true)
        try { block(backend) } finally { backend.gateway.close(); backend.close() }
    }

    @Test fun everyPlaceIsInTheListOnTheMapAndOpens() = city { backend ->
        val discovery = createDiscoveryRepository(backend.gateway, { emptySet() }, { Result.success(emptyList()) })
        val slugs = SandboxCity.places.map { it.slug }.toSet()
        assertEquals(slugs, discovery.search(DiscoveryCriteria().searchQuery(pageSize = 100)).getOrThrow().items.map { it.id }.toSet())
        val map = discovery.mapContent(MapBounds(53.84, 27.42, 53.97, 27.70), 15f, DiscoveryCriteria()).getOrThrow()
        assertEquals(slugs, map.markers.map { it.id }.toSet())
        val shops = createShopDetailsRepository(backend.gateway, SandboxBackend.BASE_URL) { 0 }
        SandboxCity.places.forEach { assertEquals(it.name, shops.getDetails(it.slug).getOrThrow().overview.title) }
    }

    @Test fun everyAuthorInTheFeedHasAProfile() = city { backend ->
        val entries = createCommunityRepository(backend.gateway, SandboxBackend.BASE_URL).feed(50).getOrThrow().entries
        assertTrue(entries.size > SandboxCity.authors.size)
        SandboxCity.authors.forEach { author ->
            assertTrue(backend.gateway.get("/api/users/${author.slug}").status.isSuccess(), author.slug)
        }
    }

    @Test fun leaderboardHasTheAccountInItsCityAndApartAmongEveryone() = city { backend ->
        val data = createActivityLeaderboardData(backend.gateway)
        val city = data.load(LeaderboardPeriod.Month, "Минск").getOrThrow()
        val mine = city.people.single { it.slug == "sandbox" }
        assertEquals(20, mine.rank)
        assertEquals(mine, city.me)
        assertEquals(listOf(1, 2, 3), city.people.take(3).map { it.rank })
        assertEquals(city.people.map { it.actions }.sortedDescending(), city.people.map { it.actions })
        val everyone = data.load(LeaderboardPeriod.AllTime, null).getOrThrow()
        assertEquals(100, everyone.people.size)
        assertTrue(everyone.people.none { it.slug == "sandbox" })
        assertEquals(128, everyone.me?.rank)
        assertTrue(data.load(LeaderboardPeriod.Week, "Гомель").getOrThrow().people.isEmpty())
        val person = createPublicProfileData(backend.gateway).getProfile(city.people.first().slug)
        assertEquals(city.people.first().userName, person.getOrThrow().nickname)
    }

    @Test fun startOfAMonthHasNoPlacesButTheLeaderboardOpens() = city { backend ->
        backend.rating = SandboxRating.NewMonth
        val profiles = createPublicProfileData(backend.gateway)
        listOf("sandbox", SandboxCity.friend.slug).forEach { slug ->
            val profile = profiles.getProfile(slug).getOrThrow()
            assertNull(profile.stats.leaderboardRank, slug)
            assertEquals("Минск", profile.city, slug)
        }
        val data = createActivityLeaderboardData(backend.gateway)
        val month = data.load(LeaderboardPeriod.Month, "Минск").getOrThrow()
        assertTrue(month.people.isEmpty())
        assertNull(month.me)
        assertEquals(41, data.load(LeaderboardPeriod.AllTime, "Минск").getOrThrow().me?.rank)
    }

    @Test fun everyNamedPhotoIsBundled() {
        val bundled = File("src/sandbox/assets/sandbox-photos").list().orEmpty().toSet()
        val named = SandboxCity.places.flatMap { it.photos } + SandboxCity.authors.map { it.avatar } +
            SandboxCity.posts(LocalDate.parse("2026-12-28")).flatMap { post -> Regex("/media/photo/([\\w.-]+)").findAll(post.toString()).map { it.groupValues[1] } }
        assertEquals(emptySet(), named.toSet() - bundled)
    }
}
