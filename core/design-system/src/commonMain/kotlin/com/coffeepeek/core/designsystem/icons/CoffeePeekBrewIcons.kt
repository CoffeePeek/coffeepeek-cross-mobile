package com.coffeepeek.core.designsystem.icons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme

import com.coffeepeek.core.designsystem.resources.Res
import com.coffeepeek.core.designsystem.resources.brew_aeropress
import com.coffeepeek.core.designsystem.resources.brew_batch
import com.coffeepeek.core.designsystem.resources.brew_chemex
import com.coffeepeek.core.designsystem.resources.brew_coffee_machine
import com.coffeepeek.core.designsystem.resources.brew_cold_brew
import com.coffeepeek.core.designsystem.resources.brew_moka_pot
import com.coffeepeek.core.designsystem.resources.brew_turkish_coffee
import com.coffeepeek.core.designsystem.resources.brew_v60
import org.jetbrains.compose.resources.DrawableResource

/** Shared vector artwork for the standard catalog methods. */
object CoffeePeekBrewIcons {
    val Aeropress: DrawableResource get() = Res.drawable.brew_aeropress
    val Batch: DrawableResource get() = Res.drawable.brew_batch
    val Chemex: DrawableResource get() = Res.drawable.brew_chemex
    val MokaPot: DrawableResource get() = Res.drawable.brew_moka_pot
    val Coffee: DrawableResource get() = CoffeePeekMapIcon.CoffeeShop.resource
    val CoffeeMachine: DrawableResource get() = Res.drawable.brew_coffee_machine
    val ColdBrew: DrawableResource get() = Res.drawable.brew_cold_brew
    val TurkishCoffee: DrawableResource get() = Res.drawable.brew_turkish_coffee
    val V60: DrawableResource get() = Res.drawable.brew_v60

    fun forCatalogName(value: String): DrawableResource {
        val name = value.lowercase()
        return when {
            "batch" in name || "батч" in name -> Batch
            "аэропресс" in name || "aeropress" in name -> Aeropress
            "chemex" in name || "кемекс" in name -> Chemex
            "moka" in name || "мока" in name || "гейзер" in name -> MokaPot
            "v60" in name || "воронк" in name || "пуровер" in name || "pour" in name -> V60
            "колд" in name || "cold" in name -> ColdBrew
            "турк" in name || "turkish" in name || "джезв" in name || "cezve" in name -> TurkishCoffee
            "машин" in name || "machine" in name || "эспрессо" in name || "espresso" in name ||
                "рожк" in name -> CoffeeMachine
            else -> Coffee
        }
    }
}

@Composable
private fun CoffeePeekBrewIconsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(CoffeePeekBrewIcons.CoffeeMachine, CoffeePeekBrewIcons.Batch, CoffeePeekBrewIcons.V60,
                CoffeePeekBrewIcons.ColdBrew, CoffeePeekBrewIcons.Aeropress, CoffeePeekBrewIcons.TurkishCoffee,
                CoffeePeekBrewIcons.Chemex, CoffeePeekBrewIcons.MokaPot).forEach {
                Icon(org.jetbrains.compose.resources.painterResource(it), null, Modifier.size(24.dp))
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekBrewIconsLightPreview() = CoffeePeekBrewIconsPreview(false)
@Preview @Composable private fun CoffeePeekBrewIconsDarkPreview() = CoffeePeekBrewIconsPreview(true)
