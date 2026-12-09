package com.coffeepeek.feature.shelf.domain.repository

import com.coffeepeek.feature.shelf.domain.model.BagScanOptions
import com.coffeepeek.feature.shelf.domain.model.BagScanResult
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.coffeepeek.feature.shelf.domain.model.BagScanStage
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness

/** Platform scanner: photo of a bag -> flat front card plus pre-moderation. Failures are [com.coffeepeek.feature.shelf.domain.model.BagScanFailure]. */
interface BagScanner {
    /** Local OCR of the selected card; no uploads. Unsupported scanners return no suggestions. */
    suspend fun readLabel(photo: ByteArray): Result<List<String>> = Result.success(emptyList())
    /** [frame] selects the pack on the upright original, before thumbnail downsampling or inpainting. */
    suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?): Result<List<String>> = readLabel(photo)

    suspend fun readiness(repair: Boolean = false): BagScannerReadiness

    /** Prepares the platform/base segmenter, or the optional inpainter when [repair] is true. Progress totals <= 0 are unknown. Safe to retry. */
    suspend fun prepare(repair: Boolean = false, onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }): Result<Unit>

    /**
     * [photo] is an encoded image (JPEG, HEIC, PNG…) as picked or captured. [onStage] hears each finished stage and [onFront]
     * the found front as soon as it is known, long before the card is ready; both may run on any thread.
     */
    suspend fun scan(photo: ByteArray, onStage: (BagScanStage) -> Unit = {}, onFront: (BagScanFrame) -> Unit = {}, options: BagScanOptions = BagScanOptions()): Result<BagScanResult>
}
