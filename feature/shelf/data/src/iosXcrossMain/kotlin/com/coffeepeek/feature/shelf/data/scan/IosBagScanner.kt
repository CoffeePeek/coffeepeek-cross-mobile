package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Local xcross builds use native Vision and omit only the optional ONNX repair runtime. */
@Suppress("UNUSED_PARAMETER")
fun createIosBagScanner(segmenter: IosBagScannerModel, inpainter: IosBagScannerModel): BagScanner {
    return NativeIosBagScanner
}

private object NativeIosBagScanner : BagScanner {
    private val lock = Mutex()
    private val pipeline = PackPipeline(IosPackImaging, UnavailableNetworks, VisionPackSubjectSegmenter)
    override suspend fun readLabel(photo: ByteArray): Result<List<String>> = visionBagLabel(photo)

    override suspend fun readLabel(photo: ByteArray, frame: BagScanFrame?): Result<List<String>> = visionBagLabel(photo, frame)

    override suspend fun readiness(repair: Boolean): BagScannerReadiness =
        if (!repair && visionSegmentationAvailable()) BagScannerReadiness.Ready else BagScannerReadiness.Disabled

    override suspend fun prepare(repair: Boolean, onProgress: (Long, Long) -> Unit): Result<Unit> =
        if (readiness(repair) == BagScannerReadiness.Ready) Result.success(Unit) else Result.failure(BagScanFailure(BagScanIssue.ModelMissing))

    override suspend fun scan(
        photo: ByteArray, onStage: (BagScanStage) -> Unit, onFront: (BagScanFrame) -> Unit, options: BagScanOptions,
    ): Result<BagScanResult> = try {
        lock.withLock {
            withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                Result.success(pipeline.scan(photo, onStage, onFront, options) { context.ensureActive() })
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: BagScanFailure) {
        Result.failure(failure)
    } catch (_: OutOfMemoryError) {
        Result.failure(BagScanFailure(BagScanIssue.OutOfMemory))
    } catch (_: Exception) {
        Result.failure(BagScanFailure(BagScanIssue.Failed))
    }
}

private object UnavailableNetworks : PackNetworks {
    override fun segment(input: FloatArray): FloatArray = throw BagScanFailure(BagScanIssue.ModelMissing)
    override fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int): ByteArray =
        throw BagScanFailure(BagScanIssue.ModelMissing)
}
