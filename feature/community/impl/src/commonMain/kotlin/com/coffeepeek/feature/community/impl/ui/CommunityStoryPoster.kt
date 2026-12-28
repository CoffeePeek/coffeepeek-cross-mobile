package com.coffeepeek.feature.community.impl.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.painterResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.coffeePeekIconPainter
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.icons.CoffeePeekMapIcon
import com.coffeepeek.core.designsystem.icons.coffeePeekMapIconPainter
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.api.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun CommunityStoryPoster(painter: Painter, description: String, modifier: Modifier = Modifier) {
    Image(painter, description, modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(CoffeePeekDimens.cardRadius)))
}

@Composable
private fun CommunityStoryPosterPreview(dark: Boolean, home: Boolean = false) = CoffeePeekTheme(darkTheme = dark) {
    val labels = CommunityStoryLabels("", "", "", "", "", "", "", "", "", "", "", "", "", "", "")
    val story = CommunityStory("preview", "CoffeePeek", null, "November 28", if (home) "Ethiopia Yirgacheffe" else "Corner Coffee Shop",
        "Bright pour-over with berry notes", 4.7, "V60 / pour-over", emptyList(), "", labels,
        coffeeBag = if (home) CommunityStoryCoffeeBag("preview-bag", "Sibaristica") else null)
    val type = CommunityStoryType(rememberTextMeasurer(), MaterialTheme.typography.bodyLarge)
    val images = if (home) mapOf("preview-bag" to coffeePeekIconPainter(CoffeePeekIcons.ShoppingBag)) else emptyMap()
    val painter = CommunityStoryPainter(story, CommunityStoryPage(story.note, emptyList()), type, images,
        coffeePeekIconPainter(CoffeePeekIcons.StarFilled), coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop),
        communityStoryBrewArtwork().map { painterResource(it) },
        if (dark) CommunityStoryStyle.Dark else CommunityStoryStyle.Light)
    CommunityStoryPoster(painter, story.title, Modifier.width(324.dp))
}

@Preview @Composable private fun CommunityStoryPosterLightPreview() = CommunityStoryPosterPreview(false)
@Preview @Composable private fun CommunityStoryPosterDarkPreview() = CommunityStoryPosterPreview(true)
@Preview @Composable private fun CommunityStoryHomePosterLightPreview() = CommunityStoryPosterPreview(false, home = true)
@Preview @Composable private fun CommunityStoryHomePosterDarkPreview() = CommunityStoryPosterPreview(true, home = true)
