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
import com.coffeepeek.core.designsystem.resources.brew_coffee_machine
import com.coffeepeek.core.designsystem.resources.brew_cold_brew
import com.coffeepeek.core.designsystem.resources.brew_turkish_coffee
import com.coffeepeek.core.designsystem.resources.brew_v60
import org.jetbrains.compose.resources.DrawableResource

/** Shared vector artwork. Mapping business names/slugs belongs to each feature. */
object CoffeePeekBrewIcons {
    val Aeropress: DrawableResource get() = Res.drawable.brew_aeropress
    val Batch: DrawableResource get() = Res.drawable.brew_batch
    val Coffee: DrawableResource get() = CoffeePeekMapIcon.CoffeeShop.resource
    val CoffeeMachine: DrawableResource get() = Res.drawable.brew_coffee_machine
    val ColdBrew: DrawableResource get() = Res.drawable.brew_cold_brew
    val TurkishCoffee: DrawableResource get() = Res.drawable.brew_turkish_coffee
    val V60: DrawableResource get() = Res.drawable.brew_v60
}

@Composable
private fun CoffeePeekBrewIconsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(CoffeePeekBrewIcons.CoffeeMachine, CoffeePeekBrewIcons.Batch, CoffeePeekBrewIcons.V60,
                CoffeePeekBrewIcons.ColdBrew, CoffeePeekBrewIcons.Aeropress, CoffeePeekBrewIcons.TurkishCoffee).forEach {
                Icon(org.jetbrains.compose.resources.painterResource(it), null, Modifier.size(24.dp))
            }
        }
    }
}

@Preview @Composable private fun CoffeePeekBrewIconsLightPreview() = CoffeePeekBrewIconsPreview(false)
@Preview @Composable private fun CoffeePeekBrewIconsDarkPreview() = CoffeePeekBrewIconsPreview(true)
