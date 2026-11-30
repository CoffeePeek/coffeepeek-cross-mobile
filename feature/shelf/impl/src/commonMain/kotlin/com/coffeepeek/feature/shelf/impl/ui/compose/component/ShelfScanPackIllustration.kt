package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/** Flat-front coffee packaging in a 92 × 132 local space, not a scanned result. */
internal fun DrawScope.drawShelfScanPack(accent: Color, ink: Color, surface: Color) {
    val outline = ink.copy(alpha = 0.24f)
    drawPath(shelfScanPackOutline(), surface)
    drawPath(shelfScanPackOutline(), outline, style = Stroke(1.2f))
    drawPackSeams(outline)
    drawPackLabel(accent, ink)
}

internal fun shelfScanPackOutline(point: (Float, Float) -> Offset = { x, y -> Offset(x, y) }) = Path().apply {
    packMoveTo(point(12f, 5f))
    packCubicTo(point(7f, 5f), point(5f, 8f), point(5f, 15f))
    packCubicTo(point(4f, 42f), point(3f, 80f), point(4f, 115f))
    packQuadTo(point(4f, 125f), point(10f, 126f))
    packQuadTo(point(46f, 127f), point(82f, 126f))
    packQuadTo(point(89f, 126f), point(89f, 118f))
    packCubicTo(point(89f, 82f), point(88f, 44f), point(87f, 15f))
    packQuadTo(point(87f, 6f), point(79f, 5f))
    packQuadTo(point(46f, 4f), point(12f, 5f))
    close()
}

private fun Path.packMoveTo(point: Offset) = moveTo(point.x, point.y)

private fun Path.packCubicTo(first: Offset, second: Offset, end: Offset) =
    cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)

private fun Path.packQuadTo(control: Offset, end: Offset) = quadraticBezierTo(control.x, control.y, end.x, end.y)

private fun DrawScope.drawPackSeams(outline: Color) {
    drawLine(outline, Offset(11f, 22f), Offset(82f, 22f), 1.2f, StrokeCap.Round)
    drawLine(outline, Offset(9f, 120f), Offset(84f, 120f), 0.9f, StrokeCap.Round)
    drawCircle(outline, 2.5f, Offset(46f, 34f), style = Stroke(0.9f))
}

private fun DrawScope.drawPackLabel(accent: Color, ink: Color) {
    val origin = Offset(25f, 48f)
    val labelSize = Size(42f, 56f)
    drawRoundRect(ink.copy(alpha = 0.025f), origin, labelSize, CornerRadius(4f))
    drawRoundRect(ink.copy(alpha = 0.14f), origin, labelSize, CornerRadius(4f), style = Stroke(0.9f))
    drawCircle(accent.copy(alpha = 0.12f), 10f, Offset(46f, 65f))
    drawCircle(accent, 10f, Offset(46f, 65f), style = Stroke(1.2f))
    withTransform({ translate(6.5f, 3f) }) { drawCoffeeBean(ink) }
    drawLine(ink.copy(alpha = 0.2f), Offset(35f, 84f), Offset(57f, 84f), 1.5f, StrokeCap.Round)
    drawLine(ink.copy(alpha = 0.14f), Offset(39f, 91f), Offset(53f, 91f), 1.5f, StrokeCap.Round)
}

private fun DrawScope.drawCoffeeBean(ink: Color) {
    val bean = Path().apply {
        moveTo(35f, 68f)
        cubicTo(29f, 64f, 34f, 54f, 41f, 55f)
        cubicTo(49f, 56f, 47f, 67f, 40f, 70f)
        quadraticBezierTo(37f, 71f, 35f, 68f)
        close()
    }
    val crease = Path().apply {
        moveTo(42f, 57f)
        cubicTo(36f, 60f, 42f, 64f, 36f, 68f)
    }
    drawPath(bean, ink.copy(alpha = 0.4f), style = Stroke(1.2f, cap = StrokeCap.Round))
    drawPath(crease, ink.copy(alpha = 0.4f), style = Stroke(1f, cap = StrokeCap.Round))
}
