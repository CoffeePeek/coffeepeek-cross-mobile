package com.coffeepeek.feature.shop.impl.ui

import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.feature.shop.impl.ui.compose.component.shopTagArtwork
import kotlin.test.Test
import kotlin.test.assertEquals

class ShopTagArtworkTest {
    @Test
    fun serviceSlugsUseTheirArtworkForBothBackendSeparators() {
        listOf("to_go", "to-go", " TO_GO ").forEach {
            assertEquals(CoffeePeekIcons.TakeawayCup, shopTagArtwork(it))
        }
        listOf("beans-for-sale", "beans_for_sale").forEach {
            assertEquals(CoffeePeekIcons.CoffeeBeanBag, shopTagArtwork(it))
        }
    }

    @Test
    fun existingAmenitiesKeepTheirArtworkWhenSlugsAreNormalized() {
        assertEquals(CoffeePeekIcons.PawPrint, shopTagArtwork("pet-friendly"))
        assertEquals(CoffeePeekIcons.Laptop, shopTagArtwork("laptop_friendly"))
        assertEquals(CoffeePeekIcons.ListStar, shopTagArtwork("unknown"))
    }
}
