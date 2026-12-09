package com.coffeepeek.feature.shelf.impl.ui.compose.model

import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScanOptions
import com.coffeepeek.feature.shelf.domain.model.BagScanMode
import com.coffeepeek.feature.shelf.domain.model.BagScanStage
import com.coffeepeek.feature.shelf.domain.model.BagScanStage.*
import com.coffeepeek.feature.shelf.domain.model.PackModerationReason
import com.coffeepeek.feature.shelf.domain.model.PackModerationStatus
import com.coffeepeek.feature.shelf.impl.ui.compose.model.ShelfStageStatus.*
import com.coffeepeek.feature.shelf.impl.ui.data.ShelfDay
import com.coffeepeek.feature.shelf.impl.ui.scanResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ShelfStageOutcomesTest {
    private fun outcomes(done: Set<BagScanStage>, status: PackModerationStatus? = null, reasons: List<PackModerationReason> = emptyList(),
        failure: BagScanIssue? = null) =
        ShelfAddState(ShelfDay(2026, 10, 27), stagesDone = done, result = status?.let { scanResult(it, reasons) }, failure = failure,
            scanOptions = BagScanOptions(repair = true))
            .stageOutcomes().map { it.status }

    @Test fun aRetakeReasonFailsTheStageThatProducedIt() {
        assertEquals(listOf(Done, Done, Failed, Done),
            outcomes(BagScanStage.entries.toSet(), PackModerationStatus.Retake, listOf(PackModerationReason.ObjectsOnBag)))
    }

    @Test fun noFrontFailsAlignmentAndSkipsWhatNeverRan() {
        assertEquals(listOf(Done, Failed, Skipped, Skipped),
            outcomes(setOf(Segmentation, Front), PackModerationStatus.Retake, listOf(PackModerationReason.EdgesNotFound)))
    }

    @Test fun hintsOnlyWarn() {
        assertEquals(listOf(Done, Warning, Done, Warning), outcomes(BagScanStage.entries.toSet(), PackModerationStatus.AcceptedWithHint,
            listOf(PackModerationReason.Tilted, PackModerationReason.Glare)))
    }

    @Test fun aScanThatBrokeOffFailsTheStageItWasIn() {
        assertEquals(listOf(Done, Failed, Skipped, Skipped), outcomes(setOf(Segmentation), failure = BagScanIssue.OutOfMemory))
    }

    @Test fun basicScanDoesNotClaimRepairOrSofteningRan() {
        val state = ShelfAddState(ShelfDay(2026, 10, 27), stagesDone = setOf(Segmentation, Front))
        assertEquals(listOf(Segmentation, Front), state.stageOutcomes().map { it.stage })
    }

    @Test fun manualRepairDoesNotClaimSegmentationRan() {
        val state = ShelfAddState(ShelfDay(2026, 10, 27),
            scanOptions = BagScanOptions(mode = BagScanMode.Manual, repair = true))
        assertEquals(listOf(Front, Repair, Soften), state.scanStages)
    }

    @Test fun basicRejectionExplainsCoverageWithoutInventingARepairStage() {
        val state = ShelfAddState(ShelfDay(2026, 10, 27), stagesDone = setOf(Segmentation, Front),
            result = scanResult(PackModerationStatus.Retake, listOf(PackModerationReason.BagCovered)))
        val stages = state.stageOutcomes()
        assertEquals(listOf(Segmentation, Front), stages.map { it.stage })
        assertEquals(Failed, stages.last().status)
        assertEquals(listOf(PackModerationReason.BagCovered), stages.last().reasons)
    }

    @Test fun activeAttemptDoesNotReusePreviousResultsWarnings() {
        val state = ShelfAddState(ShelfDay(2026, 10, 27), step = ShelfAddStep.Scanning,
            stagesDone = setOf(Segmentation, Front),
            result = scanResult(PackModerationStatus.AcceptedWithHint, listOf(PackModerationReason.Tilted)))
        assertEquals(listOf(Done, Done), state.stageOutcomes().map { it.status })
    }
}
