package com.coffeepeek.feature.community.impl.ui

import androidx.compose.ui.graphics.painter.Painter
import com.coffeepeek.feature.community.api.CommunityStory

/** Export header measurements also determine the single card's remaining content space. */
internal class CommunityStoryHeader(story: CommunityStory, type: CommunityStoryType,
    star: Painter, cup: Painter, dark: Boolean) {
    val title = if (story.coffeeBag == null) type.measure(story.title, 76, bold = true, maxLines = 3)
        else type.measure(story.title, 52, 692, bold = true, maxLines = 2)
    val roaster = story.coffeeBag?.roaster?.let { type.measure(it, 36, 692, maxLines = 1) }
    val headingTextHeight = title.size.height + (roaster?.let { it.size.height + 8f } ?: 0f)
    val headingHeight = if (story.coffeeBag == null) headingTextHeight else maxOf(168f, headingTextHeight)
    val name = type.measure(story.author, 44, 692, true, maxLines = 2)
    val date = type.measure(story.date, 36, 692, maxLines = 1)
    val authorHeight = maxOf(136f, name.size.height + date.size.height + 8f)
    val titleTop = 44f + authorHeight + 28f
    val metadata = CommunityStoryMetadata(story, type, star, cup, dark)
    val metadataHeight = if (metadata.height > 0) metadata.height + 16f else 0f
    val bodyTop = titleTop + headingHeight + metadataHeight
    val availableHeight = (1600f - bodyTop - 156f).coerceAtLeast(0f).toDouble()
}
