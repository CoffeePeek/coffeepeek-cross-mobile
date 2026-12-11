package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.*
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.usecase.PackNotFound
import com.coffeepeek.feature.shelf.domain.usecase.moderate
import com.coffeepeek.feature.shelf.domain.usecase.isValidBagScanFrame
import kotlin.math.max
import kotlin.math.roundToInt

/** Upright ARGB pixels, row by row. */
internal class PackImage(val width: Int, val height: Int, val pixels: IntArray)

/** What the platform's graphics stack does for the scan: decoding, scaling, the perspective stretch and JPEG. */
internal interface PackImaging {
    /** The photo upright, at most [maxSide] on its longer side; [BagScanFailure] with UnreadablePhoto when it cannot be read. */
    fun decode(photo: ByteArray, maxSide: Int): PackImage

    /** [image] scaled down so its longer side is at most [maxSide]; a smaller image is returned as is. */
    fun scaledDown(image: PackImage, maxSide: Int): PackImage

    /** [quad] of [image] stretched onto an opaque upright [width] x [height] rectangle; pixels outside the photo are black. */
    fun rectified(image: PackImage, quad: Quad, width: Int, height: Int): PackImage

    fun jpeg(image: PackImage, quality: Int): ByteArray
}

/** The two networks. Each call opens its model for that call only, so at most one of them is in memory. */
internal interface PackNetworks {
    /** U2-Net-p on a normalised [1, 3, SEGMENTER_SIDE, SEGMENTER_SIDE] input; its first output. */
    fun segment(input: FloatArray): FloatArray

    /** MI-GAN's pipeline on uint8 CHW [image] and [known] (255 keeps a pixel); uint8 CHW out. ModelMissing while not downloaded. */
    fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int): ByteArray
}

/** Basic scans preserve photographed pixels; generative repair and colour processing require explicit opt-in. */
internal class PackPipeline(
    private val imaging: PackImaging,
    private val networks: PackNetworks,
    private val segmenter: PackSubjectSegmenter = OnnxPackSubjectSegmenter(networks),
) {
    suspend fun scan(
        photo: ByteArray, onStage: (BagScanStage) -> Unit, onFront: (BagScanFrame) -> Unit,
        options: BagScanOptions = BagScanOptions(), checkCancelled: () -> Unit = {},
    ): BagScanResult {
        val progress = PackScanProgress(onStage, checkCancelled)
        progress.check()
        val full = imaging.decode(photo, PHOTO_SIDE)
        progress.check()
        return when (options.mode) {
            BagScanMode.Original -> output(imaging.scaledDown(full, OUTPUT_SIDE), null, null, progress, adjustLight = false)
            BagScanMode.Manual -> manual(full, options, onFront, progress)
            BagScanMode.Automatic -> automatic(full, options.repair, onFront, progress)
        }
    }

    private suspend fun automatic(full: PackImage, repair: Boolean, onFront: (BagScanFrame) -> Unit, progress: PackScanProgress): BagScanResult {
        val working = imaging.scaledDown(full, WORKING_SIDE)
        val masks = segmenter.subjects(working).checkedSubjectMasks(working)
        progress.check()
        progress.completed(BagScanStage.Segmentation)
        val selected = selectPackFront(working, masks, progress::check)
        progress.completed(BagScanStage.Front)
        if (selected == null) return rejected(null, null, progress)
        val front = selected.front
        val frame = front.quad.frame(working)
        onFront(frame)
        val quality = selected.quality
        if (moderate(quality).status == PackModerationStatus.Retake) return rejected(frame, quality, progress)
        return finishAutomatic(full, working, selected.subject, front.quad, quality, repair, progress)
    }

    private fun finishAutomatic(
        full: PackImage, working: PackImage, subject: BooleanArray, quad: Quad,
        quality: PackQuality, repair: Boolean, progress: PackScanProgress,
    ): BagScanResult {
        progress.check()
        val image = crop(full, quad.frame(working).quad(full))
        val missing = missingAfterRectify(subject, working.width, working.height, quad, image.width, image.height)
        val repaint = if (repair) repaintMask(missing, image.pixels, image.width, image.height) else missing
        val measured = quality.copy(repaintShare = repaint.count { it }.toDouble() / repaint.size)
        if (moderate(measured).status == PackModerationStatus.Retake) return rejected(quad.frame(working), measured, progress)
        val enhanced = if (repair) enhance(image, repaint, progress) else EnhancedPack(image, 0.0)
        return output(enhanced.image, quad.frame(working), measured.copy(strongGlare = enhanced.glare), progress)
    }

    private fun manual(full: PackImage, options: BagScanOptions, onFront: (BagScanFrame) -> Unit, progress: PackScanProgress): BagScanResult {
        val frame = options.frame?.takeIf(::isValidBagScanFrame) ?: throw BagScanFailure(BagScanIssue.InvalidFrame)
        val image = crop(full, frame.quad(full))
        progress.completed(BagScanStage.Front)
        onFront(frame)
        val repaint = if (options.repair) repaintMask(BooleanArray(image.pixels.size), image.pixels, image.width, image.height) else null
        val enhanced = if (repaint != null) enhance(image, repaint, progress).image else image
        return output(enhanced, frame, null, progress)
    }

    private fun crop(full: PackImage, quad: Quad): PackImage {
        val (sourceWidth, sourceHeight) = quad.rectangle()
        val maxSide = minOf(OUTPUT_SIDE, max(sourceWidth, sourceHeight).roundToInt()).coerceAtLeast(1)
        val (width, height) = quad.outputSize(maxSide)
        return imaging.rectified(full, quad, width, height)
    }

    private fun enhance(image: PackImage, mask: BooleanArray, progress: PackScanProgress): EnhancedPack {
        progress.check()
        if (mask.count { it } > mask.size * 0.10) throw BagScanFailure(BagScanIssue.Failed)
        val repaired = if (mask.none { it }) image else networks.inpainted(image, mask)
        progress.completed(BagScanStage.Repair)
        val softened = soften(repaired.pixels, image.width, image.height)
        progress.completed(BagScanStage.Soften)
        return EnhancedPack(PackImage(image.width, image.height, softened.pixels), softened.strongGlareShare.toDouble())
    }

    private fun output(image: PackImage, frame: BagScanFrame?, quality: PackQuality?, progress: PackScanProgress, adjustLight: Boolean = true): BagScanResult {
        progress.check()
        val adjusted = if (adjustLight) normalizePackExposure(image) else image
        val card = ShelfBagCard(imaging.jpeg(adjusted, JPEG_QUALITY), "image/jpeg", "bag.jpg")
        progress.check()
        return BagScanResult(card, image.width, image.height, frame, quality,
            quality?.let(::moderate) ?: PackModeration(PackModerationStatus.Accepted, emptyList()), progress.timings())
    }

    private fun rejected(frame: BagScanFrame?, quality: PackQuality?, progress: PackScanProgress): BagScanResult =
        BagScanResult(null, 0, 0, frame, quality, quality?.let(::moderate) ?: PackNotFound, progress.timings())

    private companion object {
        const val PHOTO_SIDE = 2400
        const val WORKING_SIDE = 1280
        const val OUTPUT_SIDE = 720
        const val JPEG_QUALITY = 85
    }
}

private fun Quad.frame(image: PackImage) =
    BagScanFrame((0 until 4).map { (x(it) / image.width).toFloat() to (y(it) / image.height).toFloat() })

private fun BagScanFrame.quad(image: PackImage) = Quad(DoubleArray(8) { i ->
    if (i % 2 == 0) points[i / 2].first.toDouble() * image.width else points[i / 2].second.toDouble() * image.height
})

private class EnhancedPack(val image: PackImage, val glare: Double)
