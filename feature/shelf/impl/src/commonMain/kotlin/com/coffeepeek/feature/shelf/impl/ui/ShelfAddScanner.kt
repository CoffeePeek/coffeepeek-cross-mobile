package com.coffeepeek.feature.shelf.impl.ui

import com.coffeepeek.feature.shelf.api.ShelfPhoto
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.domain.usecase.isValidBagScanFrame
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.ShelfScannerStatus.*
import kotlinx.coroutines.*

/** Owns cancellable photo work; the ViewModel still owns all state and the screen lifetime. */
internal class ShelfAddScanner(
    private val scanner: BagScanner,
    private val scope: CoroutineScope,
    private val state: () -> ShelfAddState,
    private val update: (ShelfAddState.() -> ShelfAddState) -> Unit,
) {
    private var scanJob: Job? = null
    private var readinessJob: Job? = null
    private var downloadJob: Job? = null
    private var repairJob: Job? = null
    private var beforeCamera = ShelfAddStep.Intro
    private var beforeCrop = ShelfAddStep.Retake
    private var baseOptions = BagScanOptions()

    fun initialize() {
        readinessJob = scope.launch {
            val status = scannerStatus { scanner.readiness() }
            currentCoroutineContext().ensureActive()
            update { if (scanner == Checking) copy(scanner = status) else this }
            if (status is NeedsDownload) download()
            resumePrepared()
        }
    }

    fun close() {
        readinessJob?.cancel()
        readinessJob = null
        cancel()
    }

    fun handle(action: ShelfAddAction): Boolean = when (action) {
        ShelfAddAction.DownloadScanner -> handled(::download)
        ShelfAddAction.OpenCamera -> handled(::openCamera)
        ShelfAddAction.CloseCamera -> handled(::closeCamera)
        is ShelfAddAction.PhotoPicked -> handled { pick(action.photo) }
        ShelfAddAction.EditBounds -> handled(::editBounds)
        is ShelfAddAction.MoveCorner -> handled { moveCorner(action) }
        ShelfAddAction.ApplyBounds -> handled(::applyBounds)
        ShelfAddAction.CancelBounds -> handled(::cancelBounds)
        ShelfAddAction.UseOriginal -> handled { process(BagScanOptions(mode = BagScanMode.Original)) }
        ShelfAddAction.RequestRepair -> handled(::requestRepair)
        ShelfAddAction.CancelRepair -> handled(::cancelRepair)
        ShelfAddAction.UndoRepair -> handled(::undoRepair)
        ShelfAddAction.RevealFinished -> handled { update { revealed() } }
        ShelfAddAction.CardLanded -> handled { update { copy(cardLanding = false) } }
        else -> false
    }

    private fun handled(block: () -> Unit): Boolean {
        block()
        return true
    }

    private fun cancel() {
        cancelScan()
        stopDownload()
        cancelRepair()
    }

    private fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
        update { copy(scanRevision = scanRevision + 1) }
    }

    private fun stopDownload() {
        downloadJob?.cancel()
        downloadJob = null
        update { if (scanner is Downloading) copy(scanner = DownloadFailed) else this }
    }

    private fun pick(photo: ShelfPhoto) {
        if (state().saving) return
        cancelScan()
        cancelRepair()
        update {
            copy(photo = photo, step = ShelfAddStep.Preparing, scanOptions = BagScanOptions(),
                result = null, baseResult = null, liveFrame = null, stagesDone = emptySet(),
                failure = null, message = null, cardLanding = false)
        }
        preparePhoto()
    }

    private fun preparePhoto() {
        if (state().step != ShelfAddStep.Preparing || state().photo == null) return
        download()
        resumePrepared()
    }

    private fun resumePrepared() {
        val state = state()
        if (state.step == ShelfAddStep.Preparing && state.photo != null && state.scanner == Ready) process(BagScanOptions())
    }

    private fun openCamera() {
        if (state().saving || state().step == ShelfAddStep.Camera) return
        beforeCamera = restingStep()
        cancelScan()
        cancelRepair()
        update { copy(step = ShelfAddStep.Camera, message = null) }
    }

    private fun closeCamera() {
        if (state().step != ShelfAddStep.Camera) return
        update { copy(step = beforeCamera) }
        preparePhoto()
    }

    private fun restingStep(): ShelfAddStep = when (state().step) {
        ShelfAddStep.Scanning, ShelfAddStep.Revealing ->
            if (state().result?.card != null) ShelfAddStep.Form else ShelfAddStep.Retake
        else -> state().step
    }

    private fun editBounds() {
        val state = state()
        if (state.photo == null || state.saving) return
        beforeCrop = restingStep()
        cancel()
        val frame = state.result?.frame ?: state.liveFrame ?: defaultShelfCropFrame()
        update {
            copy(step = ShelfAddStep.Crop, cropFrame = frame.takeIf(::isValidBagScanFrame) ?: defaultShelfCropFrame(),
                message = null, cardLanding = false)
        }
    }

    private fun moveCorner(action: ShelfAddAction.MoveCorner) {
        if (state().step != ShelfAddStep.Crop || action.index !in 0..3 || !action.x.isFinite() || !action.y.isFinite()) return
        update {
            val points = cropFrame.points.toMutableList()
            points[action.index] = action.x.coerceIn(0f, 1f) to action.y.coerceIn(0f, 1f)
            copy(cropFrame = BagScanFrame(points))
        }
    }

    private fun applyBounds() {
        val state = state()
        if (state.step != ShelfAddStep.Crop || !state.cropValid) return
        process(BagScanOptions(mode = BagScanMode.Manual, frame = state.cropFrame))
    }

    private fun cancelBounds() {
        if (state().step != ShelfAddStep.Crop) return
        update { copy(step = beforeCrop) }
        preparePhoto()
    }

    private fun download() {
        if (state().scanner !is NeedsDownload && state().scanner != DownloadFailed) return
        if (downloadJob?.isActive == true || state().saving) return
        val total = (state().scanner as? NeedsDownload)?.bytes ?: 0L
        update { copy(scanner = Downloading(0, total)) }
        downloadJob = scope.launch {
            val context = currentCoroutineContext()
            val result = scanRequest { prepareModel(repair = false) { done, all ->
                context.ensureActive()
                update { if (scanner is Downloading) copy(scanner = Downloading(done, all)) else this }
            } }
            context.ensureActive()
            update { copy(scanner = if (result.isSuccess) Ready else DownloadFailed) }
            resumePrepared()
        }
    }

    private fun process(options: BagScanOptions) {
        val snapshot = state()
        val photo = snapshot.photo ?: return
        if (snapshot.saving) return
        cancelScan()
        stopDownload()
        if (!options.repair) cancelRepair()
        val fallback = snapshot.result?.takeIf { it.card != null && it.moderation.status != PackModerationStatus.Retake }
        val fallbackOptions = snapshot.scanOptions
        update {
            copy(step = ShelfAddStep.Scanning, scanOptions = options, failure = null, message = null,
                stagesDone = emptySet(), liveFrame = options.frame, cardLanding = false,
                baseResult = if (options.repair) fallback else null)
        }
        val revision = state().scanRevision
        scanJob = scope.launch { runScan(photo, options, revision, fallback, fallbackOptions) }
    }

    private suspend fun runScan(
        photo: ShelfPhoto, options: BagScanOptions, revision: Long,
        fallback: BagScanResult?, fallbackOptions: BagScanOptions,
    ) {
        val context = currentCoroutineContext()
        val outcome = scanRequest { scanner.scan(photo.bytes,
            onStage = { stage -> context.ensureActive(); update { if (scanRevision == revision) copy(stagesDone = stagesDone + stage) else this } },
            onFront = { frame -> context.ensureActive(); update { if (scanRevision == revision) copy(liveFrame = frame) else this } },
            options = options) }
        context.ensureActive()
        if (state().scanRevision != revision) return
        if (outcome.isFailure) failed(outcome.exceptionOrNull(), options, fallback, fallbackOptions)
        else finishWithAutomaticRepair(photo, outcome.getOrThrow(), options, revision, fallback, fallbackOptions)
        delay(2_500)
        update { if (scanRevision == revision) revealed() else this }
    }

    private suspend fun finishWithAutomaticRepair(
        photo: ShelfPhoto, basic: BagScanResult, options: BagScanOptions, revision: Long,
        fallback: BagScanResult?, fallbackOptions: BagScanOptions,
    ) {
        if (basic.card != null && !options.repair) update { copy(baseResult = basic) }
        val enhanced = automaticRepair(photo, basic, options, revision)
        currentCoroutineContext().ensureActive()
        if (state().scanRevision != revision) return
        completed(enhanced ?: basic, options, fallback, fallbackOptions)
        if (enhanced != null) update { copy(baseResult = basic) }
    }

    private suspend fun automaticRepair(photo: ShelfPhoto, basic: BagScanResult, options: BagScanOptions, revision: Long): BagScanResult? {
        val frame = basic.frame ?: return null
        if (options.repair || options.mode == BagScanMode.Original || basic.card == null) return null
        return try {
            scanRequest {
                if (!prepareAutomaticRepair(revision)) return@scanRequest Result.failure(BagScanFailure(BagScanIssue.ModelMissing))
                scanner.scan(photo.bytes, options = BagScanOptions(BagScanMode.Manual, frame, repair = true))
            }.getOrNull()?.takeIf { it.card != null && state().scanRevision == revision }
        } finally {
            update { if (scanRevision == revision) copy(repair = null) else this }
        }
    }

    private suspend fun prepareAutomaticRepair(revision: Long): Boolean {
        update { copy(repair = Checking) }
        val status = scannerStatus { scanner.readiness(true) }
        if (status == Ready) return true
        if (status !is NeedsDownload) return false
        update { copy(repair = Downloading(0, status.bytes)) }
        val result = prepareModel(true) { done, total ->
            update { if (scanRevision == revision) copy(repair = Downloading(done, total)) else this }
        }
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return result.isSuccess
    }

    private suspend fun failed(failure: Throwable?, options: BagScanOptions, fallback: BagScanResult?, fallbackOptions: BagScanOptions) {
        val issue = (failure as? BagScanFailure)?.issue ?: BagScanIssue.Failed
        if (fallback != null) {
            restore(fallback, fallbackOptions, issue)
            return
        }
        val status = if (issue == BagScanIssue.ModelMissing && options.mode == BagScanMode.Automatic)
            scannerStatus { scanner.readiness() } else null
        currentCoroutineContext().ensureActive()
        update {
            copy(failure = issue, result = null, baseResult = null,
                step = if (status is NeedsDownload) ShelfAddStep.Preparing else ShelfAddStep.Retake,
                scanner = status ?: scanner)
        }
        if (status is NeedsDownload) download()
    }

    private fun completed(result: BagScanResult, options: BagScanOptions, fallback: BagScanResult?, fallbackOptions: BagScanOptions) {
        val rejected = result.card == null || result.moderation.status == PackModerationStatus.Retake
        if (rejected && fallback != null) {
            restore(fallback, fallbackOptions, BagScanIssue.Failed)
            return
        }
        if (!options.repair) baseOptions = options
        update {
            copy(result = result, step = when {
                rejected -> ShelfAddStep.Retake
                options.mode != BagScanMode.Automatic -> ShelfAddStep.Form
                else -> ShelfAddStep.Revealing
            }, baseResult = if (options.repair) fallback else null)
        }
    }

    private fun restore(result: BagScanResult, options: BagScanOptions, issue: BagScanIssue) {
        update {
            copy(result = result, scanOptions = options, baseResult = null, repair = null, step = ShelfAddStep.Form,
                failure = null, liveFrame = result.frame, message = ShelfAddMessage.ScanFailed(issue))
        }
    }

    private fun requestRepair() {
        val snapshot = state()
        if (!snapshot.canRepair || snapshot.busy || snapshot.step != ShelfAddStep.Form || snapshot.repair != null) return
        update { copy(repair = Checking) }
        repairJob = scope.launch {
            val status = scannerStatus { scanner.readiness(repair = true) }
            currentCoroutineContext().ensureActive()
            update { copy(repair = status) }
            if (status == Ready) startRepair()
            else if (status is NeedsDownload) downloadRepair()
            else if (status == Disabled || status == DownloadFailed) repairFailed()
        }
    }

    private fun downloadRepair() {
        val total = (state().repair as? NeedsDownload)?.bytes ?: return
        update { copy(repair = Downloading(0, total)) }
        repairJob = scope.launch {
            val context = currentCoroutineContext()
            val outcome = scanRequest { prepareModel(repair = true) { done, all ->
                context.ensureActive()
                update { if (repair is Downloading) copy(repair = Downloading(done, all)) else this }
            } }
            context.ensureActive()
            if (outcome.isSuccess) startRepair() else repairFailed()
        }
    }

    private fun startRepair() {
        val frame = state().result?.frame ?: return
        baseOptions = state().scanOptions
        update { copy(repair = null) }
        process(BagScanOptions(mode = BagScanMode.Manual, frame = frame, repair = true))
    }

    private suspend fun prepareModel(repair: Boolean, progress: (Long, Long) -> Unit): Result<Unit> {
        return withTimeoutOrNull(180_000) { scanner.prepare(repair, progress) }
            ?: Result.failure(BagScanFailure(BagScanIssue.ModelDownload))
    }

    private fun repairFailed() {
        update { copy(repair = null, message = ShelfAddMessage.ScanFailed(BagScanIssue.ModelDownload)) }
    }

    private fun cancelRepair() {
        val automatic = state().step == ShelfAddStep.Scanning && state().repair != null && state().baseResult != null
        repairJob?.cancel()
        repairJob = null
        update { copy(repair = null) }
        if (automatic || state().scanOptions.repair && state().step == ShelfAddStep.Scanning) undoRepair()
    }

    private fun undoRepair() {
        val original = state().baseResult ?: return
        if (state().saving) return
        cancelScan()
        update {
            copy(result = original, baseResult = null, scanOptions = baseOptions, step = ShelfAddStep.Form,
                liveFrame = original.frame, failure = null, stagesDone = emptySet())
        }
    }
}

private fun ShelfAddState.revealed(): ShelfAddState =
    if (step == ShelfAddStep.Revealing) copy(step = ShelfAddStep.Form, cardLanding = true) else this

private suspend fun scannerStatus(read: suspend () -> BagScannerReadiness): ShelfScannerStatus = try {
    when (val readiness = read()) {
        BagScannerReadiness.Disabled -> ShelfScannerStatus.Disabled
        BagScannerReadiness.Ready -> ShelfScannerStatus.Ready
        is BagScannerReadiness.NeedsDownload -> ShelfScannerStatus.NeedsDownload(readiness.downloadBytes)
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ShelfScannerStatus.DownloadFailed
}

private suspend fun <T> scanRequest(call: suspend () -> Result<T>): Result<T> = try {
    call().also { result -> result.exceptionOrNull()?.let { if (it is CancellationException) throw it } }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Result.failure(failure)
}

