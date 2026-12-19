package com.coffeepeek.core.designsystem.icons

import kotlin.test.Test
import kotlin.test.assertEquals

class CoffeePeekShopTagIconsTest {
    private val catalogTags = mapOf(
        "roastery" to CoffeePeekIcons.Factory,
        "beans-for-sale" to CoffeePeekIcons.CoffeeBeanBag,
        "decaf" to CoffeePeekIcons.CoffeeBean,
        "to-go" to CoffeePeekIcons.TakeawayCup,
        "plant-based-milk" to CoffeePeekIcons.Leaf,
        "plan-based-milk" to CoffeePeekIcons.Leaf,
        "laptop-friendly" to CoffeePeekIcons.Laptop,
        "outside-seating" to CoffeePeekIcons.Sun,
        "breakfasts" to CoffeePeekIcons.Egg,
        "bakery" to CoffeePeekIcons.Bread,
        "confectionery" to CoffeePeekIcons.Cake,
        "pet-friendly" to CoffeePeekIcons.PawPrint,
        "vegan" to CoffeePeekIcons.Avocado,
        "gluten-free" to CoffeePeekIcons.GrainsSlash,
    )

    @Test
    fun catalogTagsUseTheSameArtworkForCanonicalAndLegacySpellings() {
        for ((slug, icon) in catalogTags) {
            assertEquals(icon, CoffeePeekShopTagIcons.forSlug(slug), slug)
            assertEquals(icon, CoffeePeekShopTagIcons.forSlug(slug.replace('-', '_')), slug)
        }
    }

    @Test
    fun legacyNameOnlyRowsAndUnknownTags() {
        assertEquals(CoffeePeekIcons.Laptop, CoffeePeekShopTagIcons.forSlug(" Laptop Friendly "))
        assertEquals(CoffeePeekIcons.PawPrint, CoffeePeekShopTagIcons.forSlug("Pet Friendly"))
        for (slug in listOf(null, "", "  ", "unknown", "not-pet-friendly")) {
            assertEquals(CoffeePeekIcons.ListStar, CoffeePeekShopTagIcons.forSlug(slug))
        }
    }
}
