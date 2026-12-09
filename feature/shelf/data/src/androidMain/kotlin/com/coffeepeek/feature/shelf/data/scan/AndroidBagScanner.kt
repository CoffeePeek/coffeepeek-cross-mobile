package com.coffeepeek.feature.shelf.data.scan

import android.content.Context
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * ML Kit is preferred on GMS devices. [segmenter] also covers native runtime failures; [inpainter] is optional repair.
 * Application composition supplies their sources (asset, HTTPS download, or a local Sandbox file).
 */
fun createAndroidBagScanner(
    context: () -> Context, segmenter: BagScannerModel, inpainter: BagScannerModel, preferPlatformSegmenter: Boolean = true, recognizeLabels: Boolean = true,
): BagScanner {
    return AndroidBagScanner(
        store = { BagScannerModels(java.io.File(context().noBackupFilesDir, "shelf-scanner"), segmenter, inpainter) },
        native = { createMlKitPackSubjectSegmenter(context().applicationContext) },
        preferPlatformSegmenter = preferPlatformSegmenter,
        onNativeFailure = ::logAndroidSubjectFailure,
        label = if (recognizeLabels) AndroidBagLabel { java.io.File(context().noBackupFilesDir, "shelf-label") } else null,
    )
}

/** One inference at a time; each capability can prepare independently without blocking an original/manual scan. */
internal class AndroidBagScanner(
    store: () -> BagScannerModels, native: () -> AndroidSubjectSegmenter?, preferPlatformSegmenter: Boolean = true,
    imaging: PackImaging = AndroidPackImaging,
    onNativeFailure: (String, Exception) -> Unit = { _, _ -> },
    private val label: AndroidBagLabel? = null,
) : BagScanner {
    private val models by lazy(store)
    private val nativeSegmenter by lazy { if (preferPlatformSegmenter) native() else null }
    private val inference = Mutex()
    private val basePreparation = Mutex()
    private val repairPreparation = Mutex()
    private val networks = OnnxPackNetworks { models.model(it) }
    private val segmenter = RecoveringAndroidSubjectSegmenter(
        { nativeSegmenter }, OnnxAndroidSubjectSegmenter({ models }, networks), onNativeFailure,
    )
    private val pipeline by lazy {
        PackPipeline(imaging, networks, segmenter)
    }

    override suspend fun readLabel(photo: ByteArray): Result<List<String>> =
        label?.read(photo) ?: Result.success(emptyList())

    override suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?): Result<List<String>> =
        label?.read(photo, frame) ?: Result.success(emptyList())

    override suspend fun readiness(repair: Boolean): BagScannerReadiness = withContext(Dispatchers.IO) {
        if (!repair) segmenter.readiness()
        else models.missingBytes(repair).let { if (it == 0L) BagScannerReadiness.Ready else BagScannerReadiness.NeedsDownload(it) }
    }

    override suspend fun prepare(repair: Boolean, onProgress: (downloaded: Long, total: Long) -> Unit): Result<Unit> = scanResult {
        val preparation = if (repair) repairPreparation else basePreparation
        preparation.withLock { withContext(Dispatchers.IO) {
            if (readiness(repair) == BagScannerReadiness.Ready) return@withContext
            if (!repair) segmenter.prepare(onProgress)
            else models.prepare(repair, onProgress)
        } }
    }

    override suspend fun scan(photo: ByteArray, onStage: (BagScanStage) -> Unit, onFront: (BagScanFrame) -> Unit, options: BagScanOptions): Result<BagScanResult> =
        scanResult {
            inference.withLock {
                withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    pipeline.scan(photo, onStage, onFront, options) { context.ensureActive() }
                }
            }
        }
}

/** Running out of memory is a retake, never a crash; ONNX errors are reported without their native messages. */
private suspend fun <T> scanResult(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: BagScanFailure) {
    Result.failure(failure)
} catch (_: OutOfMemoryError) {
    Result.failure(BagScanFailure(BagScanIssue.OutOfMemory))
} catch (_: Exception) {
    Result.failure(BagScanFailure(BagScanIssue.Failed))
}
