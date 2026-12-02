package com.coffeepeek.admin.di.discovery

import org.koin.core.annotation.KoinInternalApi
import com.coffeepeek.admin.ui.screen.main.DiscoveryScreenRenderer
import kotlin.test.assertTrue
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoveryBindingsTest {
    @OptIn(KoinInternalApi::class)
    @Test
    fun bothContractsUseOneInstanceFactory() {
        val bindings = module { discoveryBindings { error("Registering bindings must not construct the renderer") } }

        val rendererBindings = bindings.mappings.values.filter { it.beanDefinition.primaryType == DiscoveryScreenRenderer::class }
        assertEquals(2, rendererBindings.size)
        // R8 can merge the contract classes into one key. Neither key may point to a resolving alias.
        assertEquals(1, rendererBindings.toSet().size)
        assertTrue(NativeDiscoverySessionFactory::class in rendererBindings.first().beanDefinition.secondaryTypes)
    }
}
