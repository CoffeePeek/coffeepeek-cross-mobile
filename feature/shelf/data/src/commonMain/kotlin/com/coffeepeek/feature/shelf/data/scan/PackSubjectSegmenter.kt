package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.RgbPlanes
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue

/** Foreground confidence for every upright input pixel, row-major, in the range 0..1. */
internal fun interface PackSubjectSegmenter {
    suspend fun probability(image: PackImage): FloatArray

    /** Independent objects must stay separate; the default supports single-mask engines. */
    suspend fun subjects(image: PackImage): List<FloatArray> = listOf(probability(image))
}

/** Explicit fallback for devices without a supported platform segmenter. */
internal class OnnxPackSubjectSegmenter(private val networks: PackNetworks) : PackSubjectSegmenter {
    override suspend fun probability(image: PackImage): FloatArray =
        networks.subjectProbability(RgbPlanes.of(image.pixels, image.width, image.height)).data
}

internal fun FloatArray.checkedSubjectMask(image: PackImage): FloatArray {
    if (size != image.width * image.height || any { !it.isFinite() || it !in 0f..1f }) {
        throw BagScanFailure(BagScanIssue.Failed)
    }
    return this
}

internal fun List<FloatArray>.checkedSubjectMasks(image: PackImage): List<FloatArray> {
    if (size > 4) throw BagScanFailure(BagScanIssue.Failed)
    forEach { it.checkedSubjectMask(image) }
    return this
}
