package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness

/** Fallback readiness/preparation shares the same pinned model store as inference. */
internal class OnnxAndroidSubjectSegmenter(
    private val models: () -> BagScannerModels,
    networks: PackNetworks,
) : AndroidSubjectSegmenter {
    private val segmenter = OnnxPackSubjectSegmenter(networks)

    override suspend fun readiness(): BagScannerReadiness {
        val missing = models().missingBytes(repair = false)
        return if (missing == 0L) BagScannerReadiness.Ready else BagScannerReadiness.NeedsDownload(missing)
    }

    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        models().prepare(repair = false, onProgress = progress)
    }

    override suspend fun probability(image: PackImage): FloatArray = segmenter.probability(image)
}
