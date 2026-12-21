package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp

internal class CoffeePeekSpellingUnderline {
    private var textLayout by mutableStateOf<TextLayoutResult?>(null)
    private var firstBaseline by mutableIntStateOf(AlignmentLine.Unspecified)

    fun updateLayout(result: TextLayoutResult) {
        textLayout = result
    }

    fun modifier(spelling: CoffeePeekSpellingHighlights?, color: Color): Modifier = Modifier
        .layout { measurable, constraints ->
            val text = measurable.measure(constraints)
            layout(text.width, text.height) {
                // The placed baseline includes any vertical scrolling inside the text field.
                firstBaseline = text[FirstBaseline]
                text.placeRelative(0, 0)
            }
        }
        .drawWithContent {
            drawContent()
            val layout = textLayout ?: return@drawWithContent
            if (firstBaseline == AlignmentLine.Unspecified || spelling == null) return@drawWithContent
            val ranges = spelling.rangesFor(layout.layoutInput.text.text)
            clipRect {
                translate(top = firstBaseline - layout.firstBaseline) {
                    ranges.forEach { drawCoffeePeekSpellingRange(layout, it, color) }
                }
            }
        }
}

private fun DrawScope.drawCoffeePeekSpellingRange(layout: TextLayoutResult, range: IntRange, color: Color) {
    val firstLine = layout.getLineForOffset(range.first)
    val lastLine = layout.getLineForOffset(range.last)
    for (line in firstLine..lastLine) {
        val start = maxOf(range.first, layout.getLineStart(line))
        val end = minOf(range.last + 1, layout.getLineEnd(line, visibleEnd = true))
        if (start >= end) continue
        val bounds = layout.getPathForRange(start, end).getBounds()
        val baseline = layout.getLineBaseline(line)
        val y = minOf(baseline + 2.5.dp.toPx(), layout.getLineBottom(line) - 1.dp.toPx())
        drawPath(coffeePeekSpellingWave(bounds.left, bounds.right, y), color,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.coffeePeekSpellingWave(left: Float, right: Float, y: Float): Path = Path().apply {
    moveTo(left, y)
    val halfWave = 2.5.dp.toPx()
    var x = left
    var peak = 2.dp.toPx()
    while (x < right) {
        val end = minOf(x + halfWave, right)
        quadraticTo((x + end) / 2, y + peak * (end - x) / halfWave, end, y)
        x = end
        peak = -peak
    }
}
