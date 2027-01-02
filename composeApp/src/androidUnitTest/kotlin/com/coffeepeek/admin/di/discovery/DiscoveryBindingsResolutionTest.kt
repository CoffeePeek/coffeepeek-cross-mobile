package com.coffeepeek.admin.di.discovery

import androidx.compose.runtime.Composable
import com.coffeepeek.admin.ui.screen.main.DiscoveryScreenRenderer
import com.coffeepeek.feature.discovery.impl.ui.NativeDiscoverySession
import com.coffeepeek.feature.discovery.api.EditorialCollectionsEntry
import kotlinx.coroutines.flow.Flow
import org.koin.dsl.koinApplication
import org.koin.core.Koin
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class DiscoveryBindingsResolutionTest {
    @Test
    fun rendererFirstResolvesBothContractsLazilyOnce() {
        verifyResolution(nativeFirst = false)
    }

    @Test
    fun nativeFirstResolvesBothContractsLazilyOnce() {
        verifyResolution(nativeFirst = true)
    }

    private fun verifyResolution(nativeFirst: Boolean) {
        var constructions = 0
        val app = koinApplication {
            modules(module {
                discoveryBindings {
                    constructions++
                    FakeRenderer(get())
                }
            }, editorialBindingsFixtures())
        }
        try {
            assertEquals(0, constructions)
            assertResolution(app.koin, nativeFirst)
            assertEquals(1, constructions)
        } finally {
            app.close()
        }
    }

    private fun assertResolution(koin: Koin, nativeFirst: Boolean) {
        val first = if (nativeFirst) koin.get<NativeDiscoverySessionFactory>() else koin.get<DiscoveryScreenRenderer>()
        assertSame(first, koin.get<DiscoveryScreenRenderer>())
        assertSame(first, koin.get<NativeDiscoverySessionFactory>())
        assertSame((first as FakeRenderer).editorial, koin.get<EditorialCollectionsEntry>())
        assertSame(koin.get<NativeEditorialCollectionsSessionFactory>(), koin.get<NativeEditorialCollectionsSessionFactory>())
    }

    private class FakeRenderer(val editorial: EditorialCollectionsEntry) : DiscoveryScreenRenderer, NativeDiscoverySessionFactory {
        @Composable
        override fun Tab(onMapExpandedChange: (Boolean) -> Unit, reselections: Flow<Unit>) = Unit

        @Composable
        override fun SearchTab(reselections: Flow<Unit>) = Unit

        @Composable
        override fun MapTab() = Unit

        override fun createNativeSession(): NativeDiscoverySession = error("No native session is opened by DI resolution")
    }
}
