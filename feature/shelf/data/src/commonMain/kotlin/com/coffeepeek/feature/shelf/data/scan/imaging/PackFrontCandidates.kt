package com.coffeepeek.feature.shelf.data.scan.imaging

import kotlin.math.max
import kotlin.math.min

/** Refine a bounded set of distinct rectangles; saliency coverage alone must not discard a smaller bag. */
internal fun diverseQuads(ranked: List<Quad>): List<Quad> {
    val selected = mutableListOf<Quad>()
    for (quad in ranked) {
        if (selected.any { boundingOverlap(quad, it) > 0.85 }) continue
        selected += quad
        if (selected.size == 4) break
    }
    return selected
}

private fun boundingOverlap(a: Quad, b: Quad): Double {
    val aa = a.bounds()
    val bb = b.bounds()
    val intersection = max(0.0, min(aa[2], bb[2]) - max(aa[0], bb[0])) *
        max(0.0, min(aa[3], bb[3]) - max(aa[1], bb[1]))
    val areaA = (aa[2] - aa[0]) * (aa[3] - aa[1])
    val areaB = (bb[2] - bb[0]) * (bb[3] - bb[1])
    return intersection / max(areaA + areaB - intersection, 1e-9)
}

private fun Quad.bounds() = doubleArrayOf(
    (0 until 4).minOf(::x), (0 until 4).minOf(::y),
    (0 until 4).maxOf(::x), (0 until 4).maxOf(::y),
)
