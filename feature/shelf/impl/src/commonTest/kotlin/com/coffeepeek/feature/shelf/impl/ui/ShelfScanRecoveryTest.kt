package com.coffeepeek.feature.shelf.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch
import com.coffeepeek.feature.shelf.api.ShelfPhoto
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfScanRecoveryTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val scanner = FakeBagScanner()
    private val repository = FakeShelfRepository(emptyList())
    private val frame = BagScanFrame(listOf(.1f to .1f, .9f to .1f, .9f to .9f, .1f to .9f))
    private fun model(scanner: BagScanner = this.scanner) =
        ShelfAddViewModel(repository, scanner, ShelfCoffeeSearch { Result.success(emptyList()) },
            ShelfArrivals(), testCalendar()).also { store.put("model", it) }

    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() { store.clear(); Dispatchers.resetMain() }

    private fun card(value: Byte) = BagScanResult(
        ShelfBagCard(byteArrayOf(value), "image/jpeg", "bag.jpg"), 600, 720, frame, null,
        PackModeration(PackModerationStatus.Accepted, emptyList()), BagScanTimings(0, 0, 0, 0, 0),
    )

    private fun TestScope.choose(model: ShelfAddViewModel) {
        model.onAction(ShelfAddAction.PhotoPicked(ShelfPhoto(byteArrayOf(9), false)))
        runCurrent()
        model.onAction(ShelfAddAction.RevealFinished)
        runCurrent()
    }

    @Test fun availableRepairIsAppliedAutomaticallyWithoutAnotherUserAction() = runTest {
        scanner.repairReadiness = BagScannerReadiness.Ready
        scanner.result = Result.success(card(1))
        val model = model()
        model.onAction(ShelfAddAction.PhotoPicked(ShelfPhoto(byteArrayOf(1), true)))
        runCurrent()
        assertEquals(2, scanner.scans)
        assertTrue(scanner.scannedOptions.last().repair)
        assertNotNull(model.state.value.baseResult)
    }

    @Test fun originalCanBeSavedWithoutWaitingForAutomaticPreparation() = runTest(dispatcher) {
        scanner.readiness = BagScannerReadiness.NeedsDownload(4_574_861)
        scanner.prepareGate = { awaitCancellation() }
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.UseOriginal)
        runCurrent()
        model.onAction(ShelfAddAction.Save(later = true))
        runCurrent()
        assertEquals(listOf(false), scanner.preparedModes)
        assertEquals(BagScanMode.Original, scanner.scannedOptions.single().mode)
        assertEquals(1, repository.added.size)
    }

    @Test fun manualCornersProcessWithoutModelsAndKeepTypedFields() = runTest(dispatcher) {
        scanner.readiness = BagScannerReadiness.Disabled
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.QueryChanged("My coffee"))
        model.onAction(ShelfAddAction.EditBounds)
        model.onAction(ShelfAddAction.MoveCorner(0, .2f, .15f))
        model.onAction(ShelfAddAction.ApplyBounds)
        runCurrent()
        assertEquals(BagScanMode.Manual, scanner.scannedOptions.single().mode)
        assertEquals(.2f to .15f, scanner.scannedOptions.single().frame?.points?.first())
        assertEquals("My coffee", model.state.value.form.query)
        assertEquals(ShelfAddStep.Form, model.state.value.step)
        assertTrue(scanner.preparedModes.isEmpty())
    }

    @Test fun latePreparationCannotReplaceTheChosenOriginalPhoto() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        scanner.readiness = BagScannerReadiness.NeedsDownload(100)
        scanner.prepareGate = { withContext(NonCancellable) { gate.await() } }
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.UseOriginal)
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, scanner.scans)
        assertEquals(BagScanMode.Original, model.state.value.scanOptions.mode)
        assertEquals(ShelfAddStep.Form, model.state.value.step)
    }

    @Test fun stalledAutomaticPreparationStopsWaitingAndKeepsThePhoto() = runTest(dispatcher) {
        scanner.readiness = BagScannerReadiness.NeedsDownload(100)
        scanner.prepareGate = { awaitCancellation() }
        val model = model()
        choose(model)
        advanceTimeBy(180_000)
        runCurrent()
        assertEquals(ShelfScannerStatus.DownloadFailed, model.state.value.scanner)
        assertNotNull(model.state.value.photo)
        assertEquals(ShelfAddStep.Preparing, model.state.value.step)
        assertEquals(listOf(false), scanner.preparedModes)
        model.onAction(ShelfAddAction.UseOriginal)
        runCurrent()
        assertEquals(BagScanMode.Original, model.state.value.scanOptions.mode)
    }

    @Test fun crossedCornersCannotBeApplied() = runTest(dispatcher) {
        scanner.readiness = BagScannerReadiness.Disabled
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.EditBounds)
        model.onAction(ShelfAddAction.MoveCorner(0, .99f, .99f))
        model.onAction(ShelfAddAction.ApplyBounds)
        runCurrent()
        assertFalse(model.state.value.cropValid)
        assertEquals(ShelfAddStep.Crop, model.state.value.step)
        assertEquals(0, scanner.scans)
    }

    @Test fun explicitRepairAutomaticallyWaitsForPreparationAndCanBeUndone() = runTest(dispatcher) {
        val original = card(1)
        scanner.result = Result.success(original)
        val gate = CompletableDeferred<Unit>()
        scanner.prepareGate = { gate.await() }
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.RequestRepair)
        runCurrent()
        assertEquals(ShelfScannerStatus.Downloading(0, 28_079_181), model.state.value.repair)
        assertEquals(1, scanner.scans)
        scanner.result = Result.success(card(2))
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(true), scanner.preparedModes)
        assertTrue(scanner.scannedOptions.last().repair)
        assertSame(original, model.state.value.baseResult)
        model.onAction(ShelfAddAction.UndoRepair)
        runCurrent()
        assertSame(original, model.state.value.result)
        assertFalse(model.state.value.scanOptions.repair)
    }

    @Test fun failedEnhancementPreservesUsableImageAndMetadata() = runTest(dispatcher) {
        val original = card(1)
        scanner.result = Result.success(original)
        scanner.repairReadiness = BagScannerReadiness.Ready
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.RoasterChanged("Test roaster"))
        scanner.result = Result.failure(BagScanFailure(BagScanIssue.OutOfMemory))
        model.onAction(ShelfAddAction.RequestRepair)
        runCurrent()
        assertSame(original, model.state.value.result)
        assertEquals(ShelfAddStep.Form, model.state.value.step)
        assertEquals("Test roaster", model.state.value.form.roaster)
        assertEquals(ShelfAddMessage.ScanFailed(BagScanIssue.OutOfMemory), model.state.value.message)
        assertFalse(model.state.value.scanOptions.repair)
    }

    @Test fun cancellingRepairDownloadLeavesBasicCardUsable() = runTest(dispatcher) {
        scanner.result = Result.success(card(1))
        val gate = CompletableDeferred<Unit>()
        scanner.prepareGate = { gate.await() }
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.RequestRepair)
        runCurrent()
        assertTrue(model.state.value.busy)
        model.onAction(ShelfAddAction.CancelRepair)
        runCurrent()
        assertFalse(model.state.value.busy)
        assertNull(model.state.value.repair)
        assertEquals(1, scanner.scans)
        model.onAction(ShelfAddAction.Save(later = true))
        runCurrent()
        assertEquals(1, repository.added.size)
    }

    @Test fun cancellingActiveRepairRestoresBasicCard() = runTest(dispatcher) {
        val original = card(1)
        scanner.result = Result.success(original)
        scanner.repairReadiness = BagScannerReadiness.Ready
        val model = model()
        choose(model)
        scanner.gate = { awaitCancellation() }
        model.onAction(ShelfAddAction.RequestRepair)
        runCurrent()
        assertEquals(ShelfAddStep.Scanning, model.state.value.step)
        model.onAction(ShelfAddAction.CancelRepair)
        runCurrent()
        assertSame(original, model.state.value.result)
        assertEquals(ShelfAddStep.Form, model.state.value.step)
        assertFalse(model.state.value.busy)
        model.onAction(ShelfAddAction.Save(later = true))
        runCurrent()
        assertEquals(1, repository.added.size)
    }

    @Test fun lateCancelledAttemptCannotOverwriteOriginalFallback() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = object : BagScanner by scanner {
            override suspend fun scan(photo: ByteArray, onStage: (BagScanStage) -> Unit,
                onFront: (BagScanFrame) -> Unit, options: BagScanOptions): Result<BagScanResult> {
                if (options.mode == BagScanMode.Automatic) {
                    withContext(NonCancellable) { gate.await() }
                    onFront(frame)
                    return Result.success(card(1))
                }
                return Result.success(card(2))
            }
        }
        val model = model(fake)
        choose(model)
        model.onAction(ShelfAddAction.UseOriginal)
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(BagScanMode.Original, model.state.value.scanOptions.mode)
        assertEquals(2.toByte(), model.state.value.result?.card?.bytes?.single())
        assertEquals(ShelfAddStep.Form, model.state.value.step)
    }

    @Test fun leavingChangedFormAsksBeforeDiscardAndCancelsWork() = runTest(dispatcher) {
        val model = model()
        choose(model)
        model.onAction(ShelfAddAction.Close)
        runCurrent()
        assertTrue(model.state.value.confirmDiscard)
        model.onAction(ShelfAddAction.CancelClose)
        runCurrent()
        assertFalse(model.state.value.confirmDiscard)
        assertNotNull(model.state.value.photo)
        model.onAction(ShelfAddAction.Close)
        model.onAction(ShelfAddAction.ConfirmClose)
        runCurrent()
        assertEquals(ShelfAddEvent.Close, model.events.first())
    }

    @Test fun cancellingBoundsResumesACompletedReadinessCheck() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = object : BagScanner by scanner {
            override suspend fun readiness(repair: Boolean): BagScannerReadiness {
                gate.await()
                return BagScannerReadiness.Ready
            }
        }
        val model = model(fake)
        choose(model)
        model.onAction(ShelfAddAction.EditBounds)
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(0, scanner.scans)
        model.onAction(ShelfAddAction.CancelBounds)
        runCurrent()
        assertEquals(1, scanner.scans)
        assertEquals(ShelfAddStep.Revealing, model.state.value.step)
    }

    @Test fun confirmingClosePreventsLateReadinessFromStartingScan() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val fake = object : BagScanner by scanner {
            override suspend fun readiness(repair: Boolean): BagScannerReadiness {
                withContext(NonCancellable) { gate.await() }
                return BagScannerReadiness.Ready
            }
        }
        val model = model(fake)
        choose(model)
        model.onAction(ShelfAddAction.Close)
        model.onAction(ShelfAddAction.ConfirmClose)
        runCurrent()
        assertEquals(ShelfAddEvent.Close, model.events.first())
        gate.complete(Unit)
        runCurrent()
        assertEquals(0, scanner.scans)
    }
}

