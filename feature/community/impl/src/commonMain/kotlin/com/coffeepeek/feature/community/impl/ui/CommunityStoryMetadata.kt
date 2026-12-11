package com.coffeepeek.feature.community.impl.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.feature.community.api.CommunityStory
import kotlin.math.roundToInt

/** Measured rating/drink row; long drinks wrap below the rating within two lines. */
internal class CommunityStoryMetadata(story: CommunityStory, type: CommunityStoryType,
    private val star: Painter, private val cup: Painter, dark: Boolean) : Painter() {
    private val ink = if (dark) CoffeePeekColors.DarkTextPrimary else CoffeePeekColors.LightTextPrimary
    private val muted = if (dark) CoffeePeekColors.DarkTextSecondary else CoffeePeekColors.LightTextSecondary
    private val label = type.measure(story.labels.authorRating, 35)
    private val value = story.rating?.let { type.measure(((it * 10).roundToInt() / 10.0).toString(), 42, bold = true) }
    private val labelWidth = if (story.labels.authorRating.isBlank()) 0f else label.size.width + 16f
    private val ratingWidth = value?.let { labelWidth + 56f + it.size.width } ?: 0f
    private val ratingHeight = value?.let { maxOf(60f, it.size.height.toFloat(), label.size.height.toFloat()) } ?: 0f
    private val drink = story.drink?.takeIf(String::isNotBlank)?.let { type.measure(it, 36, 792, maxLines = 2) }
    private val inline = value != null && drink != null && ratingWidth + 120f + drink.size.width <= 848f
    private val drinkHeight = drink?.let { maxOf(52f, it.size.height.toFloat()) } ?: 0f
    val height = if (inline) maxOf(ratingHeight, drinkHeight)
        else ratingHeight + drinkHeight + if (value != null && drink != null) 12f else 0f
    override val intrinsicSize = Size(848f, height)

    override fun DrawScope.onDraw() {
        rating()
        drink?.let { text ->
            val x = if (inline) ratingWidth + 64f else 0f
            val y = if (inline || value == null) 0f else ratingHeight + 12f
            if (inline) drawLine(muted.copy(alpha = .22f), Offset(x - 32f, 4f), Offset(x - 32f, 52f), 1.5f)
            translate(x, y + 4f) { with(cup) { draw(Size(44f, 44f), colorFilter = ColorFilter.tint(muted)) } }
            drawText(text, muted, Offset(x + 56f, y))
        }
    }

    private fun DrawScope.rating() {
        val text = value ?: return
        if (labelWidth > 0) drawText(label, muted, Offset(0f, 4f))
        translate(labelWidth, 4f) { with(star) { draw(Size(44f, 44f), colorFilter = ColorFilter.tint(CoffeePeekColors.Primary)) } }
        drawText(text, ink, Offset(labelWidth + 56f, 0f))
    }
}
