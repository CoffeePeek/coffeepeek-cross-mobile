package com.coffeepeek.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

/** Shared artwork for shop amenities, independent of the screen and platform. */
object CoffeePeekShopTagIcons {
    fun forSlug(slug: String?): ImageVector = when (slug?.trim()?.lowercase()?.replace('_', '-')?.replace(' ', '-')) {
        "roastery" -> CoffeePeekIcons.Factory
        "beans-for-sale" -> CoffeePeekIcons.CoffeeBeanBag
        "decaf" -> CoffeePeekIcons.CoffeeBean
        "to-go" -> CoffeePeekIcons.TakeawayCup
        "plan-based-milk", "plant-based-milk" -> CoffeePeekIcons.Leaf
        "laptop-friendly" -> CoffeePeekIcons.Laptop
        "outside-seating" -> CoffeePeekIcons.Sun
        "breakfasts" -> CoffeePeekIcons.Egg
        "bakery" -> CoffeePeekIcons.Bread
        "confectionery" -> CoffeePeekIcons.Cake
        "pet-friendly" -> CoffeePeekIcons.PawPrint
        "vegan" -> CoffeePeekIcons.Avocado
        "gluten-free" -> CoffeePeekIcons.GrainsSlash
        else -> CoffeePeekIcons.ListStar
    }
}
