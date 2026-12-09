package com.coffeepeek.feature.shelf.data.scan

import kotlinx.cinterop.*
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import kotlinx.coroutines.*
import platform.ImageIO.kCGImagePropertyOrientationUp
import platform.Vision.*

/** Vision OCR is local and uses system models; recognition failure never blocks the bag form. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal suspend fun visionBagLabel(photo: ByteArray, frame: BagScanFrame? = null): Result<List<String>> = try {
    withContext(Dispatchers.Default) {
        val image = packLabelImage(IosPackImaging, photo, frame)
        currentCoroutineContext().ensureActive()
        val lines = autoreleasepool { image.withCgImage { source ->
            val handler = VNImageRequestHandler(source, kCGImagePropertyOrientationUp, emptyMap<Any?, Any>())
            recognizeBagText(handler)
        } }
        currentCoroutineContext().ensureActive()
        Result.success(lines)
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: OutOfMemoryError) {
    Result.failure(IllegalStateException("Label image too large"))
} catch (_: Exception) {
    Result.failure(IllegalStateException("Label recognition unavailable"))
}

@OptIn(ExperimentalForeignApi::class)
private fun recognizeBagText(handler: VNImageRequestHandler): List<String> {
    val request = VNRecognizeTextRequest()
    request.recognitionLevel = VNRequestTextRecognitionLevelAccurate
    request.recognitionLanguages = listOf("ru-RU", "en-US")
    request.usesLanguageCorrection = false
    check(handler.performRequests(listOf(request), null))
    return request.results.orEmpty().mapNotNull { item ->
        val observation = item as? VNRecognizedTextObservation
        (observation?.topCandidates(1u)?.firstOrNull() as? VNRecognizedText)?.string
    }.take(100)
}
