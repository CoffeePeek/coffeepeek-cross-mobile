package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

/**
 * Vision handles basic extraction without an application model. [segmenter] remains a factory compatibility parameter;
 * [inpainter] may be prepared in the background but is applied only on explicit repair. Creating the scanner touches no files and no network.
 */
fun createIosBagScanner(segmenter: IosBagScannerModel, inpainter: IosBagScannerModel): BagScanner = IosBagScanner {
    val client = HttpClient(Darwin) {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
    }
    IosBagScannerModels("${applicationSupport()}/shelf-scanner", segmenter, inpainter, client)
}

/** Inference is serialized; background model preparation never blocks a model-free photo. */
internal class IosBagScanner(store: () -> IosBagScannerModels) : BagScanner {
    private val models by lazy(store)
    private val lock = Mutex()
    private val preparationLock = Mutex()
    private val pipeline = PackPipeline(IosPackImaging, OrtPackNetworks { models.model(it) }, VisionPackSubjectSegmenter)

    override suspend fun readLabel(photo: ByteArray): Result<List<String>> = visionBagLabel(photo)

    override suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?): Result<List<String>> = visionBagLabel(photo, frame)

    override suspend fun readiness(repair: Boolean): BagScannerReadiness {
        if (!repair) return if (visionSegmentationAvailable()) BagScannerReadiness.Ready else BagScannerReadiness.Disabled
        return withContext(Dispatchers.IO) {
            models.missingBytes(true).let { if (it == 0L) BagScannerReadiness.Ready else BagScannerReadiness.NeedsDownload(it) }
        }
    }

    override suspend fun prepare(repair: Boolean, onProgress: (downloaded: Long, total: Long) -> Unit): Result<Unit> = scanResult {
        if (repair) preparationLock.withLock { withContext(Dispatchers.IO) { models.prepare(true, onProgress) } }
        else if (!visionSegmentationAvailable()) throw BagScanFailure(BagScanIssue.ModelMissing)
    }

    override suspend fun scan(photo: ByteArray, onStage: (BagScanStage) -> Unit, onFront: (BagScanFrame) -> Unit, options: BagScanOptions): Result<BagScanResult> =
        scanResult {
            lock.withLock {
                withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    pipeline.scan(photo, onStage, onFront, options) { context.ensureActive() }
                }
            }
        }
}

/** ONNX Runtime and Core Graphics errors are reported without their native messages. */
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

@OptIn(ExperimentalForeignApi::class)
private fun applicationSupport(): String =
    NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
