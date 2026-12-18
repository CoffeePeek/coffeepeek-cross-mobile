package com.coffeepeek.feature.contributions.impl

import com.coffeepeek.feature.contributions.domain.model.CatalogOption
import com.coffeepeek.feature.contributions.impl.ui.compactShopOptions
import com.coffeepeek.feature.contributions.impl.ui.matchingShopRoasters
import kotlin.test.Test
import kotlin.test.assertEquals

class ShopFeatureOptionsTest {
    private val roasters = List(7) { CatalogOption("r$it", "Обжарщик $it") }

    @Test fun collapsedListShowsFiveOptionsAndKeepsSelectionsOutsideTheFirstFive() {
        assertEquals(roasters.take(5), compactShopOptions(roasters, emptySet()))
        assertEquals(roasters.take(5) + roasters.last(), compactShopOptions(roasters, setOf("r1", "r6")))
    }

    @Test fun searchFindsOptionsBeyondTheFirstFiveIgnoringCaseAndPadding() {
        assertEquals(listOf(roasters.last()), matchingShopRoasters(roasters, "  ЖАРЩИК 6 "))
        assertEquals(emptyList(), matchingShopRoasters(roasters, "unknown"))
    }
}
