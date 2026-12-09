package com.coffeepeek.feature.shelf.data.scan.imaging

import com.coffeepeek.feature.shelf.domain.model.PackQuality

/** Geometry signals of the fitted [front] against its subject mask (the grid copy the scorer judged). */
internal fun frontQuality(front: FrontFit, subject: BooleanArray, width: Int, height: Int): PackQuality {
    val scorer = front.scorer
    val quad = front.quad.scaled(scorer.scale)
    val (w, h) = front.quad.rectangle()
    return PackQuality(
        sideSupport = scorer.supports(quad).average(),
        aspect = w / h,
        angleDeviation = front.quad.angleDeviation(),
        quadShare = scorer.coverage(quad).third.toDouble() / (scorer.width * scorer.height),
        borderTouch = frontBorderTouch(subject, width, height, front.quad),
        clutterOutside = frontClutter(scorer, quad),
        repaintShare = 0.0,
        strongGlare = 0.0,
    )
}

private fun frontClutter(scorer: QuadScorer, quad: Quad): Double {
    var polygon = 0
    var clutter = 0
    for (y in 0 until scorer.height) {
        val span = quad.rowSpan(y, scorer.width)
        for (x in 0 until scorer.width) {
            val i = y * scorer.width + x
            if (span != null && x in span) polygon++ else if (scorer.mask[i] && scorer.textured[i]) clutter++
        }
    }
    return clutter.toDouble() / maxOf(polygon, 1)
}

/** A hand or monitor touching the photo edge does not mean the fitted bag itself is cut off. */
private fun frontBorderTouch(subject: BooleanArray, width: Int, height: Int, quad: Quad): Double {
    val border = (0 until width).flatMap { listOf(it, (height - 1) * width + it) } +
        (0 until height).flatMap { listOf(it * width, it * width + width - 1) }
    return border.count { i -> subject[i] && quad.rowSpan(i / width, width)?.contains(i % width) == true }.toDouble() / border.size
}
