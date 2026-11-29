package com.coffeepeek.feature.community.impl.ui

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.coffeepeek.core.designsystem.theme.CoffeePeekColors
import com.coffeepeek.feature.community.api.*
import kotlin.math.roundToInt

internal class CommunityStoryType(val measurer: TextMeasurer, val style: TextStyle) {
    fun measure(text: String, size: Int = 36, width: Int = 816, bold: Boolean = false): TextLayoutResult =
        measurer.measure(text, style.copy(fontSize = size.sp, lineHeight = (size * 1.38f).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            constraints = Constraints(maxWidth = width), density = Density(1f))
}

/** One measured composition is used for both the live preview and the 1080×1920 PNG. */
internal class CommunityStoryPainter(private val story: CommunityStory, private val page: CommunityStoryPage,
    private val type: CommunityStoryType, private val photos: Map<String, Painter>, private val star: Painter,
    private val cup: Painter, private val heart: Painter, private val brews: List<Painter>,
    private val style: CommunityStoryStyle, private val number: String,
) : Painter() {
    override val intrinsicSize = Size(1080f, 1920f)
    private val dark = style.dark
    private val ink = if (dark) CoffeePeekColors.DarkTextPrimary else CoffeePeekColors.LightTextPrimary
    private val muted = if (dark) CoffeePeekColors.DarkTextSecondary else CoffeePeekColors.LightTextSecondary
    private val surface = if (dark) CoffeePeekColors.DarkSurface else CoffeePeekColors.LightSurface
    private val title = type.measure(story.title, 50, bold = true)
    private val note = type.measure(page.note)
    private val titleHeight = title.size.height.toFloat()
    private val noteHeight = if (page.note.isBlank()) 0f else note.size.height + 18f
    private val pictureHeight = if (page.photos.isEmpty()) 0f else 582f
    private val ratingHeight = if (story.rating == null) 0f else 64f
    private val drink = story.drink?.takeIf(String::isNotBlank)?.let { type.measure(it, 32, 720) }
    private val drinkHeight = maxOf(44f, drink?.size?.height?.toFloat() ?: 0f) + 18f
    private val height = 280f + titleHeight + ratingHeight + noteHeight + pictureHeight + drinkHeight

    override fun DrawScope.onDraw() {
        withTransform({ scale(size.width / 1080, size.height / 1920, Offset.Zero) }) {
            drawRect(if (dark) CoffeePeekColors.DarkBackground else Color(0xFFF8F1DD), size = intrinsicSize)
            if (style.patterned) brewPattern()
            val y = (1920f - height) / 2
            panel(y)
            content(y)
        }
    }

    private fun DrawScope.panel(y: Float) {
        for (spread in 8 downTo 1) drawRoundRect(Color.Black.copy(alpha = .009f),
            Offset(72f - spread, y + spread * 2), Size(936f + spread * 2, height), CornerRadius(48f))
        drawRoundRect(surface, Offset(72f, y), Size(936f, height), CornerRadius(48f))
        drawRoundRect(muted.copy(alpha = .18f), Offset(72f, y), Size(936f, height), CornerRadius(48f), style = Stroke(1.5f))
    }

    private fun DrawScope.content(y: Float) {
        author(y + 36)
        drawText(title, ink, Offset(132f, y + 152))
        var next = y + 162 + titleHeight
        story.rating?.let { rating(it, next); next += ratingHeight }
        if (page.note.isNotBlank()) { drawText(note, ink, Offset(132f, next)); next += noteHeight }
        if (pictureHeight > 0) { photoRow(next); next += pictureHeight }
        drink(next)
        brand(y + height - 86f)
    }

    private fun DrawScope.author(y: Float) {
        val avatar = story.avatar?.let(photos::get)
        drawCircle(Color(0xFFF8F1DD), 48f, Offset(180f, y + 48))
        if (avatar != null) clipPath(Path().apply { addOval(Rect(132f, y, 228f, y + 96)) }) {
            paintPhoto(avatar, Rect(132f, y, 228f, y + 96))
        } else drawText(type.measure(story.author.take(1).uppercase(), 38, 60, true),
            CoffeePeekColors.LightTextPrimary, Offset(164f, y + 20))
        drawText(type.measure(story.author, 36, 700, true), ink, Offset(248f, y + 4))
        drawText(type.measure(story.date, 28, 700), muted, Offset(248f, y + 54))
    }

    private fun DrawScope.rating(value: Double, y: Float) {
        repeat(5) { index ->
            val x = 132f + index * 58f
            translate(x, y) { with(star) { draw(Size(48f, 48f), colorFilter = ColorFilter.tint(muted.copy(alpha = .3f))) } }
            clipRect(x, y, x + 48f * (value - index).toFloat().coerceIn(0f, 1f), y + 48f) {
                translate(x, y) { with(star) { draw(Size(48f, 48f), colorFilter = ColorFilter.tint(CoffeePeekColors.Primary)) } }
            }
        }
        val label = ((value * 10).roundToInt() / 10.0).toString()
        drawText(type.measure(label, 36, 160), ink, Offset(440f, y - 3))
    }

    private fun DrawScope.photoRow(y: Float) {
        val width = if (page.photos.size == 1) 816f else 396f
        page.photos.forEachIndexed { index, url ->
            val rect = Rect(Offset(132f + index * 420f, y), Size(width, 560f))
            clipPath(Path().apply { addRoundRect(RoundRect(rect, CornerRadius(28f))) }) {
                photos[url]?.let { paintPhoto(it, rect) }
            }
        }
    }

    private fun DrawScope.brewPattern() {
        if (brews.isEmpty()) return
        repeat(12) { row -> repeat(7) { column ->
            val x = column * 180f - if (row % 2 == 0) 40f else 130f
            val y = row * 180f - 40f
            withTransform({
                translate(x, y)
                rotate(if ((row + column) % 2 == 0) -16f else 16f, Offset(48f, 48f))
            }) {
                with(brews[(row * 3 + column) % brews.size]) {
                    draw(Size(96f, 96f), colorFilter = ColorFilter.tint(muted.copy(alpha = if (dark) .18f else .14f)))
                }
            }
        } }
    }

    private fun DrawScope.paintPhoto(painter: Painter, rect: Rect) {
        val original = painter.intrinsicSize.takeIf { it.width > 0 && it.height > 0 } ?: rect.size
        val scale = maxOf(rect.width / original.width, rect.height / original.height)
        val fitted = original * scale
        translate(rect.left + (rect.width - fitted.width) / 2, rect.top + (rect.height - fitted.height) / 2) {
            with(painter) { draw(fitted) }
        }
    }

    private fun DrawScope.brand(y: Float) {
        drawLine(muted.copy(alpha = .22f), Offset(132f, y - 22), Offset(948f, y - 22), 1.5f)
        val coffee = type.measure("Coffee", 44, 400, true)
        val peek = type.measure("Peek", 44, 240, true)
        val x = 948f - coffee.size.width - peek.size.width
        drawText(coffee, ink, Offset(x, y))
        drawText(peek, CoffeePeekColors.Primary, Offset(x + coffee.size.width, y))
        if (number.isNotEmpty()) drawText(type.measure(number, 26, 170), muted, Offset(132f, y + 12))
    }

    private fun DrawScope.drink(y: Float) {
        translate(132f, y) { with(heart) { draw(Size(48f, 48f), colorFilter = ColorFilter.tint(CoffeePeekColors.Primary)) } }
        val label = drink ?: return
        val x = 948f - label.size.width
        translate(x - 56f, y + 4f) { with(cup) { draw(Size(40f, 40f), colorFilter = ColorFilter.tint(muted)) } }
        drawText(label, muted, Offset(x, y))
    }
}
