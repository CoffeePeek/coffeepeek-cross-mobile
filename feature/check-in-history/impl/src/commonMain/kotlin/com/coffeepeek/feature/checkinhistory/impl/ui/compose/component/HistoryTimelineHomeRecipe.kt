package com.coffeepeek.feature.checkinhistory.impl.ui.compose.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.coffeepeek.core.designsystem.component.CoffeePeekPostBrewContent
import com.coffeepeek.core.designsystem.component.coffeePeekPostShelfBagCardImage
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.checkinhistory.domain.model.HomeHistoryEntry
import com.coffeepeek.feature.checkinhistory.domain.model.HomeHistoryPhoto
import com.coffeepeek.feature.checkinhistory.domain.model.HomeHistoryRecipe
import com.coffeepeek.feature.checkinhistory.impl.resources.*
import com.coffeepeek.feature.checkinhistory.impl.ui.data.historyBrewMethodLabel
import com.coffeepeek.feature.checkinhistory.impl.ui.data.timelineBagPhoto
import com.coffeepeek.feature.checkinhistory.impl.ui.data.timelineDose
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun HistoryTimelineHomeRecipe(entry: HomeHistoryEntry, image: HistoryImageContent?) {
    val recipe = entry.recipe
    val details = historyTimelineRecipeDetails(recipe)
    val bag = entry.timelineBagPhoto()
    CoffeePeekPostBrewContent(
        name = recipe.beanName?.takeIf(String::isNotBlank)
            ?: stringResource(Res.string.history_shelf_bag).takeIf { bag != null },
        roaster = recipe.roasterName, details = details, separator = stringResource(Res.string.history_recipe_separator),
        rating = recipe.tasteScore,
        bag = bag?.let { url -> { HistoryPhoto(url, Modifier.coffeePeekPostShelfBagCardImage(), ContentScale.Fit, image) } },
    )
}

@Composable
private fun historyTimelineRecipeDetails(recipe: HomeHistoryRecipe): String = listOfNotNull(
    recipe.brewMethodCode?.let { historyBrewMethodLabel(it) },
    recipe.timelineDose()?.let { stringResource(Res.string.history_dose, it.toString()) },
    recipe.brewDurationSeconds?.let { stringResource(Res.string.history_seconds, it) },
).joinToString(stringResource(Res.string.history_recipe_separator))

@Composable private fun HomeRecipePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val entry = previewHomeHistoryEntry().copy(shelfBagCard = HomeHistoryPhoto("bag", "preview-bag"),
        recipe = previewHomeHistoryEntry().recipe.copy(roasterName = "CoffeePeek"))
    HistoryTimelineHomeRecipe(entry, null)
}
@Preview @Composable private fun HomeRecipeLightPreview() = HomeRecipePreview(false)
@Preview @Composable private fun HomeRecipeDarkPreview() = HomeRecipePreview(true)
