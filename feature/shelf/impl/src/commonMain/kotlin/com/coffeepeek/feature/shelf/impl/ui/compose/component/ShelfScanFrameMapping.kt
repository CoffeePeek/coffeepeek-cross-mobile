package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame

/** Maps the decorative 92 × 132 pouch into the found front; never changes scanner/crop coordinates. */
internal fun BagScanFrame.pouchMapping(size: Size): ((Float, Float) -> Offset)? {
    if (points.size != 4 || points.any { !it.first.isFinite() || !it.second.isFinite() }) return null
    if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0f || size.height <= 0f) return null
    val corners = points.map { (x, y) -> Offset(x * size.width, y * size.height) }
    return { x, y ->
        val top = lerp(corners[0], corners[1], x / 92f)
        val bottom = lerp(corners[3], corners[2], x / 92f)
        lerp(top, bottom, y / 132f)
    }
}
