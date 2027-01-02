package com.coffeepeek.admin.sandbox.backend

import kotlin.test.*

class SandboxModesTest {
    @Test fun firstChoiceOfEverySettingIsOrdinary() {
        val normal = SandboxModes()
        assertTrue(listOf(normal.scenario, normal.discovery, normal.feed, normal.contributions, normal.cities, normal.rating, normal.authPolicy, normal.updatePolicy)
            .all { it.ordinal == 0 })
    }

    @Test fun onlyListsThatTheAppReadsOnceNeedARestart() {
        val normal = SandboxModes()
        assertTrue(normal.copy(cities = SandboxCities.Several).needsRestart(normal))
        assertTrue(normal.needsRestart(normal.copy(discovery = SandboxDiscovery.CatalogEmpty)))
        assertFalse(normal.copy(discovery = SandboxDiscovery.Paged, feed = SandboxFeed.Failure, scenario = SandboxScenario.Slow).needsRestart(normal))
    }

    @Test fun switchingOneModeSetsItInTheServerAndTheOrdinaryModesReturn() {
        val backend = SandboxBackend(byteArrayOf(1))
        try {
            val changed = SandboxModes(scenario = SandboxScenario.SaveError, feed = SandboxFeed.Empty, contributions = SandboxContributions.Paged)
            backend.apply(changed, SandboxModes())
            assertEquals(listOf(SandboxScenario.SaveError, SandboxFeed.Empty, SandboxContributions.Paged), listOf(backend.scenario, backend.feed, backend.contributions))
            backend.apply(SandboxModes(), changed)
            assertEquals(listOf(SandboxScenario.Ready, SandboxFeed.Single, SandboxContributions.Seeded), listOf(backend.scenario, backend.feed, backend.contributions))
        } finally { backend.gateway.close(); backend.close() }
    }
}
