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
    Image(painter, description, modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(CoffeePeekDimens.radius2xl)))
}

@Composable
private fun CommunityStoryPosterPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val labels = CommunityStoryLabels("", "", "", "", "", "", "", "", "", "", "", "", "", "", "")
    val story = CommunityStory("preview", "CoffeePeek", null, "28 ноября", "Кофейня у дома",
        "Яркая воронка с нотами ягод\nМесто, в которое хочется вернуться", 4.7, "V60 / воронка", emptyList(), "", labels)
    val type = CommunityStoryType(rememberTextMeasurer(), MaterialTheme.typography.bodyLarge)
    val painter = CommunityStoryPainter(story, CommunityStoryPage(story.note, emptyList()), type, emptyMap(),
        coffeePeekIconPainter(CoffeePeekIcons.StarFilled), coffeePeekMapIconPainter(CoffeePeekMapIcon.CoffeeShop),
        coffeePeekIconPainter(CoffeePeekIcons.FavoriteFilled), communityStoryBrewArtwork().map { painterResource(it) },
        if (dark) CommunityStoryStyle.Dark else CommunityStoryStyle.Light, "")
    CommunityStoryPoster(painter, story.title, Modifier.width(324.dp))
}

@Preview @Composable private fun CommunityStoryPosterLightPreview() = CommunityStoryPosterPreview(false)
@Preview @Composable private fun CommunityStoryPosterDarkPreview() = CommunityStoryPosterPreview(true)
