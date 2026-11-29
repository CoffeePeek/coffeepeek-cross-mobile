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
    private val dark: Boolean, private val photoBackground: Boolean, private val number: String,
    private val brand: Painter? = null,
) : Painter() {
    override val intrinsicSize = Size(1080f, 1920f)
    private val ink = if (dark) CoffeePeekColors.DarkTextPrimary else CoffeePeekColors.LightTextPrimary
    private val muted = if (dark) CoffeePeekColors.DarkTextSecondary else CoffeePeekColors.LightTextSecondary
    private val surface = if (dark) CoffeePeekColors.DarkSurface else CoffeePeekColors.LightSurface
    private val title = type.measure(story.title, 50, bold = true)
    private val note = type.measure(page.note)
    private val titleHeight = title.size.height.toFloat()
    private val noteHeight = if (page.note.isBlank()) 0f else note.size.height + 24f
    private val pictureHeight = if (page.photos.isEmpty() || photoBackground) 0f else 470f
    private val ratingHeight = if (story.rating == null) 0f else 70f
    private val height = 270f + titleHeight + ratingHeight + noteHeight + pictureHeight + if (story.drink.isNullOrBlank()) 0f else 60f

    override fun DrawScope.onDraw() {
        withTransform({ scale(size.width / 1080, size.height / 1920, Offset.Zero) }) {
            drawRect(if (dark) CoffeePeekColors.DarkBackground else Color(0xFFF8F1DD), size = intrinsicSize)
            if (photoBackground) page.photos.firstOrNull()?.let { backgroundPhoto(it) }
            val y = if (photoBackground) 1920f - height - 180f else (1920f - height) / 2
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
        author(y + 52)
        drawText(title, ink, Offset(132f, y + 150))
        var next = y + 166 + titleHeight
        story.rating?.let { rating(it, next); next += ratingHeight }
        if (page.note.isNotBlank()) { drawText(note, ink, Offset(132f, next)); next += noteHeight }
        if (pictureHeight > 0) { photoRow(next); next += pictureHeight }
        story.drink?.takeIf(String::isNotBlank)?.let {
            drawText(type.measure(it, 30), muted, Offset(132f, next + 14)); next += 60f
        }
        brand(y + height - 76f)
    }

    private fun DrawScope.author(y: Float) {
        val avatar = story.avatar?.let(photos::get)
        drawCircle(Color(0xFFF8F1DD), 42f, Offset(174f, y + 42))
        if (avatar != null) clipPath(Path().apply { addOval(Rect(132f, y, 216f, y + 84)) }) {
            paintPhoto(avatar, Rect(132f, y, 216f, y + 84))
        } else drawText(type.measure(story.author.take(1).uppercase(), 38, 60, true),
            CoffeePeekColors.LightTextPrimary, Offset(160f, y + 12))
        drawText(type.measure(story.author, 34, 692, true), ink, Offset(240f, y))
        drawText(type.measure(story.date, 26, 692), muted, Offset(240f, y + 48))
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
            val rect = Rect(Offset(132f + index * 420f, y), Size(width, 440f))
            clipPath(Path().apply { addRoundRect(RoundRect(rect, CornerRadius(28f))) }) {
                photos[url]?.let { paintPhoto(it, rect) }
            }
        }
    }

    private fun DrawScope.backgroundPhoto(url: String) {
        photos[url]?.let { paintPhoto(it, Rect(Offset.Zero, intrinsicSize)) }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .5f))), size = intrinsicSize)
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
        drawLine(muted.copy(alpha = .22f), Offset(132f, y - 20), Offset(948f, y - 20), 1.5f)
        drawText(type.measure("CoffeePeek", 34, 620, true), ink, Offset(132f, y))
        brand?.let { translate(342f, y - 16f) { with(it) { draw(Size(72f, 72f)) } } }
        if (number.isNotEmpty()) drawText(type.measure(number, 26, 170), muted, Offset(830f, y + 6))
    }
}
