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

internal class CommunityStoryType(val measurer: TextMeasurer, val style: TextStyle) {
    fun measure(text: String, size: Int = 40, width: Int = 848, bold: Boolean = false): TextLayoutResult =
        measurer.measure(text, style.copy(fontSize = size.sp, lineHeight = (size * 1.38f).sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            constraints = Constraints(maxWidth = width), density = Density(1f))
}

/** One measured composition is used for both the live preview and the 1080×1920 PNG. */
internal class CommunityStoryPainter(private val story: CommunityStory, private val page: CommunityStoryPage,
    private val type: CommunityStoryType, private val photos: Map<String, Painter>, private val star: Painter,
    cup: Painter, private val brews: List<Painter>,
    private val style: CommunityStoryStyle, private val number: String,
) : Painter() {
    override val intrinsicSize = Size(1080f, 1920f)
    private val dark = style.dark
    private val ink = if (dark) CoffeePeekColors.DarkTextPrimary else CoffeePeekColors.LightTextPrimary
    private val muted = if (dark) CoffeePeekColors.DarkTextSecondary else CoffeePeekColors.LightTextSecondary
    private val surface = if (dark) CoffeePeekColors.DarkSurface else CoffeePeekColors.LightSurface
    private val title = type.measure(story.title, 76, bold = true)
    private val note = type.measure(page.note)
    private val name = type.measure(story.author, 44, 692, true)
    private val date = type.measure(story.date, 36, 692)
    private val authorHeight = maxOf(136f, name.size.height + date.size.height + 8f)
    private val titleTop = 44f + authorHeight + 28f
    private val metadata = CommunityStoryMetadata(story, type, star, cup, dark)
    private val metadataHeight = if (metadata.height > 0) metadata.height + 16f else 0f
    private val noteHeight = if (page.note.isBlank()) 0f else note.size.height + 28f
    private val pictureHeight = if (page.photos.isEmpty()) 0f else 568f
    private val height = titleTop + title.size.height + metadataHeight + pictureHeight + noteHeight + 156f
    private val marks = listOf(Triple(110f, 140f, -16f), Triple(380f, 228f, 6f), Triple(650f, 128f, 12f),
        Triple(962f, 226f, -18f), Triple(732f, 332f, -16f), Triple(132f, 1724f, 18f),
        Triple(374f, 1812f, -15f), Triple(664f, 1716f, 7f), Triple(964f, 1798f, -12f))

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
        author(y + 44)
        drawText(title, ink, Offset(116f, y + titleTop))
        var next = y + titleTop + title.size.height
        if (metadataHeight > 0) {
            translate(116f, next + 16f) { with(metadata) { draw(intrinsicSize) } }
            next += metadataHeight
        }
        if (pictureHeight > 0) { photoRow(next + 24f); next += pictureHeight }
        if (page.note.isNotBlank()) drawText(note, ink, Offset(116f, next + 28f))
        brand(y + height - 105f)
    }

    private fun DrawScope.author(y: Float) {
        val avatar = story.avatar?.let(photos::get)
        drawCircle(Color(0xFFF8F1DD), 68f, Offset(184f, y + 68))
        if (avatar != null) clipPath(Path().apply { addOval(Rect(116f, y, 252f, y + 136)) }) {
            paintPhoto(avatar, Rect(116f, y, 252f, y + 136))
        } else {
            val initial = type.measure(story.author.take(1).uppercase(), 54, 100, true)
            drawText(initial, CoffeePeekColors.LightTextPrimary, Offset(184f - initial.size.width / 2, y + (136 - initial.size.height) / 2))
        }
        val textY = y + (authorHeight - name.size.height - date.size.height - 8f) / 2
        drawText(name, ink, Offset(272f, textY))
        drawText(date, muted, Offset(272f, textY + name.size.height + 8f))
    }

    private fun DrawScope.photoRow(y: Float) {
        val width = if (page.photos.size == 1) 864f else 420f
        page.photos.forEachIndexed { index, url ->
            val rect = Rect(Offset(108f + index * 444f, y), Size(width, 544f))
            clipPath(Path().apply { addRoundRect(RoundRect(rect, CornerRadius(28f))) }) {
                photos[url]?.let { paintPhoto(it, rect) }
            }
        }
    }

    private fun DrawScope.brewPattern() {
        if (brews.isEmpty()) return
        marks.forEachIndexed { index, (x, y, angle) ->
            withTransform({
                translate(x - 56f, y - 56f)
                rotate(angle, Offset(56f, 56f))
            }) {
                with(brews[index % brews.size]) {
                    draw(Size(112f, 112f), colorFilter = ColorFilter.tint(muted.copy(alpha = if (dark) .14f else .10f)))
                }
            }
        }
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
        drawLine(muted.copy(alpha = .22f), Offset(116f, y - 22), Offset(964f, y - 22), 1.5f)
        val coffee = type.measure("Coffee", 44, 400, true)
        val peek = type.measure("Peek", 44, 240, true)
        val x = 964f - coffee.size.width - peek.size.width
        drawText(coffee, ink, Offset(x, y))
        drawText(peek, CoffeePeekColors.Primary, Offset(x + coffee.size.width, y))
        if (number.isNotEmpty()) drawText(type.measure(number, 26, 170), muted, Offset(116f, y + 12))
    }

}
