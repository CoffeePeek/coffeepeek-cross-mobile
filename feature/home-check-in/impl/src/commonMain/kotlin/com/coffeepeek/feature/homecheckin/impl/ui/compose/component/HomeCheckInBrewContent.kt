package com.coffeepeek.feature.homecheckin.impl.ui.compose.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekTimelineFooter
import com.coffeepeek.feature.homecheckin.impl.ui.data.detailDrinkName
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.core.designsystem.component.CoffeePeekPostBrewContent
import com.coffeepeek.core.designsystem.component.coffeePeekPostShelfBagCardImage
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparation
import com.coffeepeek.feature.homecheckin.domain.model.HomePreparationPhoto
import com.coffeepeek.feature.homecheckin.impl.resources.*
import com.coffeepeek.feature.homecheckin.impl.ui.compose.previewHomePreparation
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun HomeCheckInBrewContent(entry: HomePreparation, methodLabel: String?,
    image: @Composable (String, String, Modifier, Boolean) -> Unit) {
    val bag = entry.shelfBagPhoto?.let { it.thumbnailUrl?.takeIf(String::isNotBlank) ?: it.url.takeIf(String::isNotBlank) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoffeePeekPostBrewContent(
            name = entry.beanName?.takeIf(String::isNotBlank) ?: stringResource(Res.string.home_check_in_title_fallback).takeIf { bag != null }, roaster = entry.roasterName,
            details = homeBrewDetails(entry, methodLabel), separator = stringResource(Res.string.home_check_in_recipe_separator), rating = entry.tasteScore,
            ratingDescription = entry.tasteScore?.let { stringResource(Res.string.home_check_in_rating_description, it) },
            bag = bag?.let { url -> { image(url, "", Modifier.coffeePeekPostShelfBagCardImage(), true) } },
        )
        CoffeePeekTimelineFooter(null, false, "", entry.detailDrinkName())
    }
}

@Composable
private fun homeBrewDetails(entry: HomePreparation, method: String?): String = listOfNotNull(
    method,
    entry.doseGrams?.toDoubleOrNull()?.let { stringResource(Res.string.home_check_in_grams, it.toString()) },
    entry.brewDurationSeconds?.let { stringResource(Res.string.home_check_in_seconds, it) },
).joinToString(stringResource(Res.string.home_check_in_recipe_separator))

@Composable private fun HomeBrewContentPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    HomeCheckInBrewContent(previewHomePreparation().copy(shelfBagPhoto = HomePreparationPhoto("bag", "preview")), "V60") {
        _, _, modifier, _ -> Box(modifier)
    }
}
@Preview @Composable private fun HomeBrewContentLightPreview() = HomeBrewContentPreview(false)
@Preview @Composable private fun HomeBrewContentDarkPreview() = HomeBrewContentPreview(true)
