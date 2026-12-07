package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Shared heading geometry for a brew in a feed, history or detail card. */
@Composable
fun CoffeePeekPostBrewContent(
    name: String?, roaster: String?, details: String, separator: String,
    modifier: Modifier = Modifier, rating: Int? = null, ratingDescription: String? = null,
    onCoffee: (() -> Unit)? = null, openCoffeeLabel: String? = null,
    bag: (@Composable () -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (bag != null) CoffeePeekPostShelfBagRow(
            title = { CoffeePeekPostShelfBagTitle(name.orEmpty(), roaster, separator) },
            details = details.takeIf(String::isNotBlank), onClick = onCoffee,
            onClickLabel = openCoffeeLabel, showChevron = onCoffee != null, card = bag,
        ) else {
            name?.takeIf(String::isNotBlank)?.let { CoffeePeekPostShelfBagTitle(it, roaster, separator) }
            if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rating?.takeIf { it in 1..5 }?.let {
            CoffeePeekRating(it.toDouble(), activeColor = CoffeePeekColors.Primary,
                valueText = "$it.0", valueColor = MaterialTheme.colorScheme.onSurface,
                contentDescription = ratingDescription)
        }
    }
}

@Composable private fun PostBrewPreview(dark: Boolean, withBag: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekPostBrewContent("Ethiopia", "CoffeePeek", "V60 · 18 g · 150 s", " · ", rating = 4,
        bag = if (withBag) ({ Box(Modifier.size(32.dp, 48.dp).background(MaterialTheme.colorScheme.tertiaryContainer)) }) else null)
}
@Preview @Composable private fun PostBrewLightPreview() = PostBrewPreview(false, true)
@Preview @Composable private fun PostBrewDarkPreview() = PostBrewPreview(true, true)
@Preview @Composable private fun PostBrewWithoutBagLightPreview() = PostBrewPreview(false, false)
@Preview @Composable private fun PostBrewWithoutBagDarkPreview() = PostBrewPreview(true, false)
