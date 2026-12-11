package com.coffeepeek.feature.shelf.data.scan.imaging

import kotlin.math.hypot
import kotlin.math.roundToInt

/** A saliency mask can include a monitor strip below a pouch. Confirm that lower edge against the photographed rim. */
internal fun refineBottomBoundary(quad: Quad, scorer: QuadScorer, rgb: RgbPlanes): Quad {
    val photo = rgb.resizeArea(scorer.width, scorer.height)
    val reference = rimReference(quad, photo) ?: return quad
    val depth = (minOf(quad.sideLength(0), quad.sideLength(1)) * .012).coerceIn(2.0, 4.0)
    val initial = bottomEvidence(quad, photo, reference, depth)
    if (initial.first < 30 || initial.second >= initial.first * .9) return quad
    val candidates = (0..48).map { step ->
        val distance = minOf(quad.sideLength(1), quad.sideLength(3)) * .16 * step / 48
        moveBottomInward(quad, distance)
    }.filter { it.isConvex() && it.isPlausible() && it.isInside(scorer.width, scorer.height) }
    val best = candidates.filter { scorer.sideSupport(it, 2) >= .5 }
        .maxByOrNull { bottomRank(it, scorer, photo, reference, depth) } ?: return quad
    return if (bottomRank(best, scorer, photo, reference, depth) > bottomRank(quad, scorer, photo, reference, depth) + .25) best else quad
}

private fun rimReference(quad: Quad, photo: RgbPlanes): FloatArray? {
    val samples = listOf(0, 1, 3).flatMap { side -> rimSamples(quad, side, photo, 3.0) }
    if (samples.size < 60) return null
    val median = FloatArray(3) { channel -> samples.map { it[channel] }.sorted()[samples.size / 2] }
    if (samples.count { colorDistance(it, median) < 55 } < samples.size * .6) return null
    return median
}

private fun bottomEvidence(quad: Quad, photo: RgbPlanes, reference: FloatArray, depth: Double): Pair<Double, Double> {
    val inside = rimSamples(quad, 2, photo, depth)
    val outside = rimSamples(quad, 2, photo, -depth)
    if (inside.size != outside.size || inside.isEmpty()) return 0.0 to 0.0
    return inside.map { colorDistance(it, reference) }.average() to
        inside.indices.map { colorDistance(inside[it], outside[it]) }.average()
}

private fun bottomRank(quad: Quad, scorer: QuadScorer, photo: RgbPlanes, reference: FloatArray, depth: Double): Double {
    val (mismatch, contrast) = bottomEvidence(quad, photo, reference, depth)
    return -mismatch / 80 + contrast / 160 + .5 * scorer.sideSupport(quad, 2)
}

private fun rimSamples(quad: Quad, side: Int, photo: RgbPlanes, depth: Double): List<FloatArray> {
    val dx = quad.x(side + 1) - quad.x(side)
    val dy = quad.y(side + 1) - quad.y(side)
    val length = hypot(dx, dy).coerceAtLeast(1.0)
    return (0 until 32).mapNotNull { sample ->
        val t = .12 + .76 * sample / 31
        val x = (quad.x(side) + dx * t - dy / length * depth).roundToInt()
        val y = (quad.y(side) + dy * t + dx / length * depth).roundToInt()
        if (x !in 0 until photo.width || y !in 0 until photo.height) null
        else floatArrayOf(photo.r[x, y], photo.g[x, y], photo.b[x, y])
    }
}

private fun colorDistance(a: FloatArray, b: FloatArray): Double =
    kotlin.math.sqrt(a.indices.sumOf { (a[it] - b[it]).toDouble().let { delta -> delta * delta } } / 3)

private fun moveBottomInward(quad: Quad, distance: Double): Quad {
    val dx = quad.x(3) - quad.x(2)
    val dy = quad.y(3) - quad.y(2)
    val length = hypot(dx, dy).coerceAtLeast(1.0)
    return quad.moved(2, -dy / length * distance, dx / length * distance)
        .moved(3, -dy / length * distance, dx / length * distance)
}
