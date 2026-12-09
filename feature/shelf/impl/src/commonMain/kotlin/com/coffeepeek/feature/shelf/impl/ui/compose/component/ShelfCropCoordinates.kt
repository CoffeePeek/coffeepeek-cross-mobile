package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** Same pixel rectangle for the fitted photo, polygon and drag normalization at every zoom level. */
internal fun cropViewportBounds(base: Rect, viewport: Size, zoom: Float, pan: Offset): Rect {
    val center = Offset(viewport.width / 2, viewport.height / 2)
    return Rect(center + (base.topLeft - center) * zoom + pan, base.size * zoom)
}

/** Zoom about the fingers, preserving the source point under their centroid. */
internal fun cropZoomPan(pan: Offset, viewport: Size, centroid: Offset, delta: Offset, factor: Float): Offset {
    val center = Offset(viewport.width / 2, viewport.height / 2)
    return (pan + center - centroid) * factor + centroid - center + delta
}

/** Start with the selected pack large enough to edit, while retaining some surrounding photo. */
internal fun initialCropFocus(base: Rect, viewport: Size, corners: List<Pair<Float, Float>>): Pair<Float, Offset> {
    if (base.width <= 0 || base.height <= 0 || corners.size != 4) return 1f to Offset.Zero
    val left = corners.minOf { it.first }
    val right = corners.maxOf { it.first }
    val top = corners.minOf { it.second }
    val bottom = corners.maxOf { it.second }
    val zoom = minOf(viewport.width * .78f / (base.width * (right - left)).coerceAtLeast(1f),
        viewport.height * .78f / (base.height * (bottom - top)).coerceAtLeast(1f)).coerceIn(1f, 3f)
    val center = Offset(viewport.width / 2, viewport.height / 2)
    val pack = Offset(base.left + base.width * (left + right) / 2, base.top + base.height * (top + bottom) / 2)
    return zoom to (center - pack) * zoom
}
