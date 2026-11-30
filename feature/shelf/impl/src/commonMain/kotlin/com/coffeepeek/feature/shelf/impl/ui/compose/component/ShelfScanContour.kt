package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame

/** Pouch decoration, shared by camera framing and the found-object reveal. */
internal class ShelfScanContour(val outline: Path, val folds: Path)

internal fun shelfScanContour(size: Size, stroke: Float): ShelfScanContour? {
    val unit = minOf((size.width - stroke) / 100f, (size.height - stroke) / 132f)
    if (unit <= 0f) return null
    val mapping = Matrix().apply {
        translate((size.width - 100f * unit) / 2f, (size.height - 132f * unit) / 2f)
        scale(unit * 100f / 92f, unit)
    }
    return ShelfScanContour(
        shelfScanPackOutline().apply { transform(mapping) },
        shelfScanFoldLines().apply { transform(mapping) },
    )
}

internal fun BagScanFrame.scanContour(size: Size): ShelfScanContour? {
    val point = pouchMapping(size) ?: return null
    return ShelfScanContour(shelfScanPackOutline(point), shelfScanFoldLines(point))
}

private fun shelfScanFoldLines(point: (Float, Float) -> Offset = { x, y -> Offset(x, y) }) = Path().apply {
    val topLeft = point(6f, 24f)
    val topRight = point(87f, 24f)
    val bottomLeft = point(5f, 118f)
    val bottomRight = point(88f, 118f)
    moveTo(topLeft.x, topLeft.y)
    lineTo(topRight.x, topRight.y)
    moveTo(bottomLeft.x, bottomLeft.y)
    lineTo(bottomRight.x, bottomRight.y)
}
