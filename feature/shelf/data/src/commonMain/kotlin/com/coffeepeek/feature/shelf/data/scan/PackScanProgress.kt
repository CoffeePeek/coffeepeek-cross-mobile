package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanStage
import com.coffeepeek.feature.shelf.domain.model.BagScanTimings
import kotlin.time.TimeSource

/** Cancellation is checked before publishing a completed stage and after every native inference. */
internal class PackScanProgress(private val onStage: (BagScanStage) -> Unit, private val checkCancelled: () -> Unit) {
    private val started = TimeSource.Monotonic.markNow()
    private var last = started
    private val elapsed = mutableMapOf<BagScanStage, Long>()

    fun check() = checkCancelled()

    fun completed(stage: BagScanStage) {
        check()
        val now = TimeSource.Monotonic.markNow()
        elapsed[stage] = (now - last).inWholeMilliseconds
        last = now
        onStage(stage)
        check()
    }

    fun timings() = BagScanTimings(
        elapsed[BagScanStage.Segmentation] ?: 0, elapsed[BagScanStage.Front] ?: 0,
        elapsed[BagScanStage.Repair] ?: 0, elapsed[BagScanStage.Soften] ?: 0, started.elapsedNow().inWholeMilliseconds,
    )
}
