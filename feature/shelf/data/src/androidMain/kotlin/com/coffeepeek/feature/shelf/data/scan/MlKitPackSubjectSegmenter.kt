package com.coffeepeek.feature.shelf.data.scan

import android.content.Context
import android.graphics.Bitmap
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.FloatBuffer

/** Injectable at the Android scanner boundary; manual/original/repair do not require this capability. */
internal interface AndroidSubjectSegmenter : PackSubjectSegmenter {
    suspend fun readiness(): BagScannerReadiness
    suspend fun prepare(progress: (Long, Long) -> Unit)
}

internal fun createMlKitPackSubjectSegmenter(context: Context): AndroidSubjectSegmenter? {
    if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) return null
    return MlKitPackSubjectSegmenter(MlKitSubjectModule(ModuleInstall.getClient(context)))
}

internal class MlKitPackSubjectSegmenter(
    private val module: SubjectModuleCapability,
    private val client: () -> SubjectSegmenter = ::createSubjectClient,
) : AndroidSubjectSegmenter {
    private val inference = Semaphore(1)

    override suspend fun readiness(): BagScannerReadiness {
        return if (module.available()) BagScannerReadiness.Ready else BagScannerReadiness.NeedsDownload(0)
    }

    override suspend fun prepare(progress: (Long, Long) -> Unit) {
        module.prepare(progress)
    }

    override suspend fun probability(image: PackImage): FloatArray {
        return subjects(image).firstOrNull() ?: FloatArray(image.width * image.height)
    }

    override suspend fun subjects(image: PackImage): List<FloatArray> {
        // Cancelling await cannot cancel Google's Task. Keep its slot until the native work actually finishes.
        if (!inference.tryAcquire()) throw BagScanFailure(BagScanIssue.Failed)
        var scheduled = false
        try {
            val task = requestConfidence(image)
            task.addOnCompleteListener(subjectTaskExecutor) { inference.release() }
            scheduled = true
            return awaitSubjectConfidence(task)
        } finally {
            if (!scheduled) inference.release()
        }
    }

    private suspend fun requestConfidence(image: PackImage): Task<List<FloatArray>> {
        if (!module.available()) throw BagScanFailure(BagScanIssue.ModelMissing)
        currentCoroutineContext().ensureActive()
        val segmenter = client()
        var bitmap: Bitmap? = null
        var processing = false
        try {
            val input = Bitmap.createBitmap(image.pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
            bitmap = input
            val task = segmenter.process(InputImage.fromBitmap(input, 0))
            val copied = task.continueWith(subjectTaskExecutor) { completed ->
                copySubjectMasks(completed.result, image)
            }
            // onComplete also runs for a cancelled Task, whose continuation is skipped.
            copied.addOnCompleteListener(subjectTaskExecutor) { releaseSubjectInput(input, segmenter) }
            processing = true
            return copied
        } finally {
            if (!processing) releaseSubjectInput(bitmap, segmenter)
        }
    }

}

private fun createSubjectClient(): SubjectSegmenter {
    return SubjectSegmentation.getClient(subjectClientOptions())
}

internal fun subjectClientOptions(): SubjectSegmenterOptions {
    val subjects = SubjectSegmenterOptions.SubjectResultOptions.Builder().enableConfidenceMask().build()
    return SubjectSegmenterOptions.Builder().enableMultipleSubjects(subjects).build()
}

private suspend fun awaitSubjectConfidence(task: Task<List<FloatArray>>): List<FloatArray> = try {
    withTimeoutOrNull(45_000) { task.await() } ?: throw BagScanFailure(BagScanIssue.Failed)
} catch (cancelled: CancellationException) {
    currentCoroutineContext().ensureActive()
    throw BagScanFailure(BagScanIssue.Failed)
}

/** Use individual masks when available, never merge a detected person back into the bag candidate. */
internal fun copySubjectMasks(result: SubjectSegmentationResult, image: PackImage): List<FloatArray> {
    return result.subjects.sortedByDescending { it.width.toLong() * it.height }.take(4).map {
        copySubjectRegion(it.confidenceMask, it.startX, it.startY, it.width, it.height, image.width, image.height)
    }
}

private fun releaseSubjectInput(bitmap: Bitmap?, segmenter: SubjectSegmenter) {
    bitmap?.recycle()
    segmenter.close()
}

/** Copy before closing the client; never expose its native buffer or accept a mis-sized/invalid mask. */
internal fun copySubjectConfidence(buffer: FloatBuffer?, pixels: Int): FloatArray {
    if (buffer == null || pixels <= 0 || buffer.limit() != pixels) throw BagScanFailure(BagScanIssue.Failed)
    try {
        val mask = FloatArray(pixels) { buffer.get(it) }
        if (mask.any { !it.isFinite() || it !in 0f..1f }) throw BagScanFailure(BagScanIssue.Failed)
        return mask
    } catch (_: OutOfMemoryError) {
        throw BagScanFailure(BagScanIssue.OutOfMemory)
    }
}
