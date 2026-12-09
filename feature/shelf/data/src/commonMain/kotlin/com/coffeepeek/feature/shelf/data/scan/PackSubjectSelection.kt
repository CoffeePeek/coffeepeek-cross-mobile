package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.*
import com.coffeepeek.feature.shelf.domain.model.PackModerationStatus
import com.coffeepeek.feature.shelf.domain.model.PackQuality
import com.coffeepeek.feature.shelf.domain.usecase.moderate

internal class PackFrontSelection(val subject: BooleanArray, val front: FrontFit, val quality: PackQuality, val rank: Double)

/** Fit separate objects before choosing: a larger person or background object is not automatically the bag. */
internal fun selectPackFront(image: PackImage, masks: List<FloatArray>, checkCancelled: () -> Unit = {}): PackFrontSelection? {
    val rgb = RgbPlanes.of(image.pixels, image.width, image.height)
    val gray = rgb.gray()
    val regions = subjectRegions(masks.checkedSubjectMasks(image), image.width, checkCancelled)
    val fitted = regions.mapNotNull { subject ->
        checkCancelled()
        val front = fitFront(subject, image.width, image.height, gray, checkCancelled, rgb) ?: return@mapNotNull null
        val quality = frontQuality(front, subject, image.width, image.height)
        PackFrontSelection(subject, front, quality, subjectFrontRank(front, quality, image))
    }
    return fitted.maxWithOrNull(compareBy<PackFrontSelection> { moderate(it.quality).status != PackModerationStatus.Retake }
        .thenBy { it.rank })
}

private fun subjectFrontRank(front: FrontFit, quality: PackQuality, image: PackImage): Double {
    val sides = front.scorer.supports(front.quad.scaled(front.scorer.scale))
    val cx = (0 until 4).sumOf { front.quad.x(it) } / (4 * image.width) - 0.5
    val cy = (0 until 4).sumOf { front.quad.y(it) } / (4 * image.height) - 0.5
    return 0.6 * sides.min() + 0.4 * quality.sideSupport + 0.15 * quality.quadShare - 0.2 * (cx * cx + cy * cy)
}

/** Keep at most four substantial regions across all instances; split a single-mask engine's detached subjects too. */
internal fun subjectRegions(masks: List<FloatArray>, width: Int, checkCancelled: () -> Unit = {}): List<BooleanArray> {
    val regions = mutableListOf<Pair<Int, BooleanArray>>()
    for (mask in masks) {
        checkCancelled()
        val parts = components(BooleanArray(mask.size) { mask[it] > 0.5f }, width, eightConnected = false)
        for (label in (1 until parts.count).sortedByDescending { parts.areas[it] }.take(4)) {
            if (parts.areas[label] < mask.size * 0.01) continue
            if (regions.size == 4 && parts.areas[label] <= regions.minOf { it.first }) continue
            regions += parts.areas[label] to BooleanArray(mask.size) { parts.labels[it] == label }
            if (regions.size > 4) regions.removeAt(regions.indices.minBy { regions[it].first })
        }
    }
    return regions.sortedByDescending { it.first }.take(4).map { it.second }
}
