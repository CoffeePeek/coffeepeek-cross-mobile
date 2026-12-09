package com.coffeepeek.feature.shelf.domain.usecase

import com.coffeepeek.feature.shelf.domain.model.BagScanFrame

/** A clockwise, convex quad inside the upright photo, with at least 0.5% of its area. */
fun isValidBagScanFrame(frame: BagScanFrame): Boolean {
    val points = frame.points
    if (points.size != 4 || points.any { !it.first.isFinite() || !it.second.isFinite() }) return false
    if (points.any { it.first !in 0f..1f || it.second !in 0f..1f }) return false
    val turns = points.indices.map { cornerTurn(points[it], points[(it + 1) % 4], points[(it + 2) % 4]) }
    if (turns.any { it <= 0.00001f }) return false
    val area = points.indices.sumOf { i ->
        val a = points[i]
        val b = points[(i + 1) % 4]
        (a.first * b.second - a.second * b.first).toDouble()
    } / 2
    return area >= 0.005
}

private fun cornerTurn(a: Pair<Float, Float>, b: Pair<Float, Float>, c: Pair<Float, Float>): Float =
    (b.first - a.first) * (c.second - b.second) - (b.second - a.second) * (c.first - b.first)
