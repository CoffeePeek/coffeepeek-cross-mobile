package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.community.data.repository.createCommunityRepository
import com.coffeepeek.feature.discovery.data.repository.createDiscoveryRepository
import com.coffeepeek.feature.discovery.domain.model.DiscoveryCriteria
import com.coffeepeek.feature.discovery.domain.model.MapBounds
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

    @Test fun everyNamedPhotoIsBundled() {
        val bundled = File("src/sandbox/assets/sandbox-photos").list().orEmpty().toSet()
        val named = SandboxCity.places.flatMap { it.photos } + SandboxCity.authors.map { it.avatar } +
            SandboxCity.posts(LocalDate.parse("2026-12-28")).flatMap { post -> Regex("/media/photo/([\\w.-]+)").findAll(post.toString()).map { it.groupValues[1] } }
        assertEquals(emptySet(), named.toSet() - bundled)
    }
}
