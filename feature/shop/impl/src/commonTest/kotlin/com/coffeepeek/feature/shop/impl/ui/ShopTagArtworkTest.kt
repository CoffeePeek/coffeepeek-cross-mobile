package com.coffeepeek.feature.shop.impl.ui

import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.CoffeePeekShopTagIcons
import kotlin.test.Test
import kotlin.test.assertEquals

class ShopTagArtworkTest {
    @Test
    fun serviceSlugsUseTheirArtworkForBothBackendSeparators() {
        listOf("to_go", "to-go", " TO_GO ").forEach {
            assertEquals(CoffeePeekIcons.TakeawayCup, CoffeePeekShopTagIcons.forSlug(it))
        }
        listOf("beans-for-sale", "beans_for_sale").forEach {
            assertEquals(CoffeePeekIcons.CoffeeBeanBag, CoffeePeekShopTagIcons.forSlug(it))
        }
    }

    @Test
    fun existingAmenitiesKeepTheirArtworkWhenSlugsAreNormalized() {
        assertEquals(CoffeePeekIcons.PawPrint, CoffeePeekShopTagIcons.forSlug("pet-friendly"))
        assertEquals(CoffeePeekIcons.Laptop, CoffeePeekShopTagIcons.forSlug("laptop_friendly"))
        assertEquals(CoffeePeekIcons.ListStar, CoffeePeekShopTagIcons.forSlug("unknown"))
    }
}
