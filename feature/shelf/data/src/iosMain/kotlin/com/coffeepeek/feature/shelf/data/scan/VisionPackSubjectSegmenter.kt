package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import kotlinx.cinterop.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import platform.CoreVideo.*
import platform.Foundation.NSClassFromString
import platform.ImageIO.kCGImagePropertyOrientationUp
import platform.Vision.VNGenerateForegroundInstanceMaskRequest
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNInstanceMaskObservation

/** Vision owns its system model; neither availability checks nor this adapter download an application model. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun visionSegmentationAvailable(): Boolean = NSClassFromString("VNGenerateForegroundInstanceMaskRequest") != null

/** The input is already upright. Vision's scaled mask uses the same top-left pixel coordinates. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal object VisionPackSubjectSegmenter : PackSubjectSegmenter {
    override suspend fun probability(image: PackImage): FloatArray = withContext(Dispatchers.Default) {
        val context = currentCoroutineContext()
        context.ensureActive()
        if (!visionSegmentationAvailable()) throw BagScanFailure(BagScanIssue.ModelMissing)
        autoreleasepool {
            image.withCgImage { source ->
                val handler = VNImageRequestHandler(source, kCGImagePropertyOrientationUp, emptyMap<Any?, Any>())
                foregroundProbability(image, handler) { context.ensureActive() }
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun foregroundProbability(image: PackImage, handler: VNImageRequestHandler, checkCancelled: () -> Unit): FloatArray {
    val request = VNGenerateForegroundInstanceMaskRequest()
    if (!handler.performRequests(listOf(request), null)) throw BagScanFailure(BagScanIssue.Failed)
    checkCancelled()
    val observation = request.results?.firstOrNull() as? VNInstanceMaskObservation
    if (observation == null || observation.allInstances.count == 0uL) return FloatArray(image.width * image.height)
    val mask = observation.generateScaledMaskForImageForInstances(observation.allInstances, handler, null)
        ?: throw BagScanFailure(BagScanIssue.Failed)
    try {
        checkCancelled()
        return visionMaskProbability(mask, image.width, image.height, checkCancelled)
    } finally {
        CVPixelBufferRelease(mask)
    }
}

/** Copies the retained scaled Float32 mask before its owner releases it, respecting padded rows. */
@OptIn(ExperimentalForeignApi::class)
internal fun visionMaskProbability(mask: CVPixelBufferRef, width: Int, height: Int, checkCancelled: () -> Unit = {}): FloatArray {
    if (CVPixelBufferGetWidth(mask).toInt() != width || CVPixelBufferGetHeight(mask).toInt() != height ||
        CVPixelBufferIsPlanar(mask) || CVPixelBufferGetPixelFormatType(mask) != kCVPixelFormatType_OneComponent32Float) {
        throw BagScanFailure(BagScanIssue.Failed)
    }
    if (CVPixelBufferLockBaseAddress(mask, kCVPixelBufferLock_ReadOnly) != kCVReturnSuccess) throw BagScanFailure(BagScanIssue.Failed)
    try {
        return readVisionMask(mask, width, height, checkCancelled)
    } finally {
        CVPixelBufferUnlockBaseAddress(mask, kCVPixelBufferLock_ReadOnly)
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun readVisionMask(mask: CVPixelBufferRef, width: Int, height: Int, checkCancelled: () -> Unit): FloatArray {
    val rowBytes = CVPixelBufferGetBytesPerRow(mask).toInt()
    if (rowBytes < width * Float.SIZE_BYTES || rowBytes % Float.SIZE_BYTES != 0) throw BagScanFailure(BagScanIssue.Failed)
    val source = CVPixelBufferGetBaseAddress(mask)?.reinterpret<FloatVar>() ?: throw BagScanFailure(BagScanIssue.Failed)
    val stride = rowBytes / Float.SIZE_BYTES
    val result = FloatArray(width * height)
    for (y in 0 until height) {
        checkCancelled()
        for (x in 0 until width) {
            val value = source[y * stride + x]
            result[y * width + x] = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
        }
    }
    return result
}
