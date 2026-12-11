package com.coffeepeek.admin.ui.component

import com.coffeepeek.core.designsystem.icons.CoffeePeekBrewIcons
import org.jetbrains.compose.resources.DrawableResource

/** Keyword match on the method name (RU/EN). Generic coffee icon is the fallback. */
fun brewMethodIcon(name: String): DrawableResource {
    val n = name.lowercase()
    return when {
        "batch" in n || "батч" in n -> CoffeePeekBrewIcons.Batch
        "аэропресс" in n || "aeropress" in n -> CoffeePeekBrewIcons.Aeropress
        "v60" in n || "воронк" in n || "пуровер" in n || "pour" in n -> CoffeePeekBrewIcons.V60
        "колд" in n || "cold" in n -> CoffeePeekBrewIcons.ColdBrew
        "турк" in n || "turkish" in n || "джезв" in n || "cezve" in n -> CoffeePeekBrewIcons.TurkishCoffee
        "машин" in n || "machine" in n || "эспрессо" in n || "espresso" in n || "рожк" in n ->
            CoffeePeekBrewIcons.CoffeeMachine
        else -> CoffeePeekBrewIcons.Coffee
    }
}
