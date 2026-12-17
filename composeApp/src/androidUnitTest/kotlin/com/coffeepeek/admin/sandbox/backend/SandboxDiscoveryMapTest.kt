package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.discovery.data.repository.createDiscoveryRepository
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.repository.DiscoveryRepository
import com.coffeepeek.feature.discovery.domain.rules.contains
import io.ktor.client.request.delete
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class SandboxDiscoveryMapTest {
    @Test fun catalogFailureRecoversWithoutBlockingSearch() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            backend.discovery = SandboxDiscovery.CatalogFailure
            val repository = repository(backend)
            assertTrue(repository.catalogs().isFailure)
            assertTrue(repository.catalogs().isFailure)
            assertTrue(repository.search(DiscoveryCriteria().searchQuery()).getOrThrow().items.isNotEmpty())
            backend.discovery = SandboxDiscovery.Paged
            assertTrue(repository.catalogs().getOrThrow().beans.isNotEmpty())
        } finally { backend.close() }
    }

    @Test fun emptyCatalogIsSuccessfulAndDistinctFromFailure() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            backend.discovery = SandboxDiscovery.CatalogEmpty
            val catalog = repository(backend).catalogs().getOrThrow()
            assertTrue(catalog.beans.isEmpty())
            assertTrue(catalog.brewMethods.isEmpty())
            assertTrue(catalog.cities.isNotEmpty())
        } finally { backend.close() }
    }

    private val bounds = MapBounds(51.0, 22.0, 55.0, 29.0)

    private fun repository(backend: SandboxBackend): DiscoveryRepository =
        createDiscoveryRepository(backend.gateway, { emptySet() }, { Result.success(emptyList()) })

    @Test fun seededAndPagedMapUseTheSameNonCityFiltersAsSearch() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            val repository = repository(backend)
            for (mode in listOf(SandboxDiscovery.Seeded, SandboxDiscovery.Paged)) {
                backend.discovery = mode
                for (criteria in selections()) {
                    val list = repository.search(criteria.forViewport().searchQuery(pageSize = 100)).getOrThrow()
                    val map = repository.mapContent(bounds, 22f, criteria).getOrThrow()
                    assertEquals(list.items.map { it.id }.toSet(), map.markers.map { it.id }.toSet(), "$mode $criteria")
                }
            }
        } finally { backend.close() }
    }

    @Test fun eachWaveSelectsOnlyMatchingShopsOnBothSurfaces() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            backend.discovery = SandboxDiscovery.Paged
            val repository = repository(backend)
            for (wave in CoffeeWave.entries) {
                val criteria = DiscoveryCriteria(filters = DiscoveryFilters(coffeeWave = wave))
                val list = repository.search(criteria.searchQuery(pageSize = 100)).getOrThrow().items
                val markers = repository.mapContent(bounds, 22f, criteria).getOrThrow().markers
                assertEquals(setOf(wave), list.map { it.coffeeWave }.toSet())
                assertEquals(setOf(wave), markers.map { it.coffeeWave }.toSet())
                assertEquals(list.map { it.id }.toSet(), markers.map { it.id }.toSet())
            }
        } finally { backend.close() }
    }

    private fun selections(): List<DiscoveryCriteria> = listOf(
        DiscoveryFilters(), DiscoveryFilters(openOnly = true), DiscoveryFilters(newOnly = true),
        DiscoveryFilters(visitedOnly = true), DiscoveryFilters(favoritesOnly = true),
        DiscoveryFilters(cityId = "brest"), DiscoveryFilters(kind = ShopKind.Specialty),
        DiscoveryFilters(tagIds = setOf("wifi", "pets")), DiscoveryFilters(roasterIds = setOf("sandbox-light")),
        DiscoveryFilters(beanIds = setOf("arabica")), DiscoveryFilters(equipmentIds = setOf("grinder")),
        DiscoveryFilters(brewMethodIds = setOf("aeropress")), DiscoveryFilters(minRating = 4.2),
        DiscoveryFilters(coffeeWave = CoffeeWave.First), DiscoveryFilters(nearbyOnly = true, cityId = "minsk"),
    ).map { DiscoveryCriteria(filters = it, origin = Coordinates(52.0976, 23.7341)) } +
        DiscoveryCriteria("Lab", DiscoveryFilters(tagIds = setOf("wifi")))

    @Test fun mapFavoritesRefreshAndReadEndpointWorksDuringSaveErrors() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            val repository = repository(backend)
            val criteria = DiscoveryCriteria(filters = DiscoveryFilters(favoritesOnly = true))
            assertEquals(listOf("sandbox-cafe"), repository.mapContent(bounds, 22f, criteria).getOrThrow().markers.map { it.id })
            backend.gateway.delete("/api/v1/favorites/coffee_shop/sandbox-cafe")
            backend.scenario = SandboxScenario.SaveError
            assertTrue(repository.mapContent(bounds, 22f, criteria).getOrThrow().markers.isEmpty())
        } finally { backend.close() }
    }

    @Test fun clustersAndZonesCountOnlyMatchingShopsAndMapFailuresRemainFailures() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            backend.discovery = SandboxDiscovery.Paged
            val repository = repository(backend)
            val criteria = DiscoveryCriteria(filters = DiscoveryFilters(openOnly = true, cityId = "minsk"))
            val total = repository.search(criteria.forViewport().searchQuery(pageSize = 100)).getOrThrow().totalCount
            val content = repository.mapContent(bounds, 12f, criteria).getOrThrow()
            assertEquals(total, content.markers.size + content.clusters.sumOf { it.count } + content.zones.sumOf { it.shopCount })
            backend.discovery = SandboxDiscovery.MapFailure
            assertTrue(repository.mapContent(bounds, 22f, criteria).isFailure)
        } finally { backend.close() }
    }

    @Test fun aViewportOutsideTheListCityReturnsShopsFromItsOwnArea() = runTest {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            backend.discovery = SandboxDiscovery.Paged
            val repository = repository(backend)
            val criteria = DiscoveryCriteria(filters = DiscoveryFilters(cityId = "minsk"))
            val brest = MapBounds(52.0, 23.5, 52.3, 23.9)
            val list = repository.search(criteria.searchQuery(pageSize = 100)).getOrThrow()
            val map = repository.mapContent(brest, 22f, criteria).getOrThrow()
            assertTrue(map.markers.isNotEmpty())
            assertTrue(map.markers.none { marker -> list.items.any { it.id == marker.id } })
            assertTrue(map.markers.all { brest.contains(it.coordinates) })
        } finally { backend.close() }
    }
}
