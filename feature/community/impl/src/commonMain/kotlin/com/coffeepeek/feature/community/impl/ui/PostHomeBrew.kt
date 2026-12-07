package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.coffeepeek.core.designsystem.component.CoffeePeekPostBrewContent
import com.coffeepeek.core.designsystem.component.coffeePeekPostShelfBagCardImage
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.api.CommunityHost
import com.coffeepeek.feature.community.domain.model.HomePreparation
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun PostHomeBrew(recipe: HomePreparation, onCoffee: (() -> Unit)?, host: CommunityHost, modifier: Modifier) {
    val bag = recipe.shelfBagCardUrl?.takeIf(String::isNotBlank)
    CoffeePeekPostBrewContent(
        name = recipe.beanName?.takeIf(String::isNotBlank)
            ?: stringResource(Res.string.community_shelf_bag).takeIf { bag != null },
        roaster = recipe.roasterName, details = recipe.details(host.brewMethodLabel),
        separator = stringResource(Res.string.community_details_separator), modifier = modifier,
        rating = recipe.tasteScore,
        ratingDescription = recipe.tasteScore?.let { stringResource(Res.string.community_taste, it) },
        onCoffee = onCoffee, openCoffeeLabel = stringResource(Res.string.community_open_coffee),
        bag = bag?.let { url -> {
            host.image(url, null, Modifier.coffeePeekPostShelfBagCardImage(), ContentScale.Fit, null)
        } },
    )
}

@Composable private fun HomeBrewPreview(dark: Boolean, bag: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    PostHomeBrew(HomePreparation("2026-12-07", "hario-v60", "Ethiopia", 18.0, 150, 4,
        roasterName = "CoffeePeek", shelfBagCardUrl = "preview-bag".takeIf { bag }), {},
        CommunityHost(image = { _, _, modifier, _, _ -> Box(modifier.size(32.dp, 48.dp).background(MaterialTheme.colorScheme.tertiaryContainer)) }), Modifier)
}
@Preview @Composable private fun HomeBrewLightPreview() = HomeBrewPreview(false, true)
@Preview @Composable private fun HomeBrewDarkPreview() = HomeBrewPreview(true, true)
@Preview @Composable private fun HomeBrewWithoutBagLightPreview() = HomeBrewPreview(false, false)
@Preview @Composable private fun HomeBrewWithoutBagDarkPreview() = HomeBrewPreview(true, false)
