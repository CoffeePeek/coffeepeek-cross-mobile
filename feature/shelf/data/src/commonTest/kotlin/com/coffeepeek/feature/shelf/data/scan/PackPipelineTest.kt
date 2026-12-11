package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.data.scan.imaging.Quad
import com.coffeepeek.feature.shelf.data.scan.imaging.rectify
import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.BagScanIssue
import com.coffeepeek.feature.shelf.domain.model.BagScanStage
import com.coffeepeek.feature.shelf.domain.usecase.PackNotFound
import com.coffeepeek.feature.shelf.domain.model.BagScanFrame
import com.coffeepeek.feature.shelf.domain.model.BagScanMode
import com.coffeepeek.feature.shelf.domain.model.BagScanOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.*

class PackPipelineTest {
    @Test fun aBagOnATableBecomesACardWithItsFrameAndAllStages() = runTest {
        val stages = mutableListOf<BagScanStage>()
        var frame: List<Pair<Float, Float>>? = null
        val networks = SubjectIsBright()
        val result = PackPipeline(FakeImaging(bagPhoto()), networks).scan(byteArrayOf(1), { stages += it }, { frame = it.points })
        assertEquals(0, networks.repairs)
        assertEquals(listOf(BagScanStage.Segmentation, BagScanStage.Front), stages)
        assertNotNull(result.card)
        assertNotNull(result.quality)
        assertTrue(result.cardHeight > result.cardWidth, "a tall bag stays tall: ${result.cardWidth}x${result.cardHeight}")
        val corners = assertNotNull(frame)
        listOf(0.3f to 0.2f, 0.7f to 0.2f, 0.7f to 0.8f, 0.3f to 0.8f).zip(corners).forEach { (expected, found) ->
            assertTrue(abs(expected.first - found.first) < 0.03f && abs(expected.second - found.second) < 0.03f, "corner $found")
        }
    }

    @Test fun manualCropNeedsNoModelsAndPreservesThePhotographedColour() = runTest {
        val photo = PackImage(200, 150, IntArray(30_000) { BAG })
        val imaging = FakeImaging(photo)
        val options = BagScanOptions(BagScanMode.Manual, frame())
        val result = PackPipeline(imaging, NoNetworks, NoSubject).scan(byteArrayOf(1), {}, {}, options)
        assertNotNull(result.card)
        assertEquals(120, result.cardWidth)
        assertEquals(90, result.cardHeight)
        assertTrue(assertNotNull(imaging.encoded).all { it == BAG })
    }

    @Test fun manualCropContainsExactlySelectedPixelsAndExcludesSurroundingBackground() = runTest {
        val photo = PackImage(200, 150, IntArray(30_000) { index ->
            val x = index % 200
            val y = index / 200
            if (x in 40 until 160 && y in 30 until 120) BAG else 0xff2244cc.toInt()
        })
        val imaging = FakeImaging(photo)
        PackPipeline(imaging, NoNetworks, NoSubject).scan(byteArrayOf(1), {}, {}, BagScanOptions(BagScanMode.Manual, frame()))
        // Float-normalized corners can differ by one channel level after bilinear sampling.
        assertTrue(assertNotNull(imaging.encoded).all { pixel ->
            listOf(0, 8, 16).all { shift -> kotlin.math.abs((pixel shr shift and 255) - (BAG shr shift and 255)) <= 1 }
        })
    }

    @Test fun originalKeepsTheEntirePhotoWithoutLoadingEitherModel() = runTest {
        val photo = bagPhoto()
        val imaging = FakeImaging(photo)
        val result = PackPipeline(imaging, NoNetworks, NoSubject).scan(byteArrayOf(1), {}, {}, BagScanOptions(BagScanMode.Original))
        assertNotNull(result.card)
        assertNull(result.frame)
        assertContentEquals(photo.pixels, imaging.encoded)
    }

    @Test fun invalidManualBoundsAreRejectedBeforeTheWarp() = runTest {
        val crossed = BagScanFrame(listOf(0f to 0f, 1f to 1f, 1f to 0f, 0f to 1f))
        val failure = assertFailsWith<BagScanFailure> {
            PackPipeline(FakeImaging(bagPhoto()), NoNetworks).scan(byteArrayOf(1), {}, {}, BagScanOptions(BagScanMode.Manual, crossed))
        }
        assertEquals(BagScanIssue.InvalidFrame, failure.issue)
    }

    @Test fun retouchingStagesRunOnlyWhenRequested() = runTest {
        val stages = mutableListOf<BagScanStage>()
        val result = PackPipeline(FakeImaging(bagPhoto()), SubjectIsBright()).scan(
            byteArrayOf(1), { stages += it }, {}, BagScanOptions(repair = true))
        assertNotNull(result.card)
        assertEquals(BagScanStage.entries.toList(), stages)
    }

    @Test fun unsuitableGeometryIsRejectedBeforeRetouchingOrJpegEncoding() = runTest {
        val photo = PackImage(400, 300, IntArray(120_000) {
            if (it % 400 in 40..360 && it / 400 in 100..180) BAG else GROUND
        })
        val imaging = FakeImaging(photo)
        val result = PackPipeline(imaging, SubjectIsBright()).scan(byteArrayOf(1), {}, {}, BagScanOptions(repair = true))
        assertNull(result.card)
        assertNull(imaging.encoded)
        assertEquals(0, result.timings.repair)
    }

    @Test fun cancellationAfterInferencePreventsFurtherStagesAndOutput() = runTest {
        var cancelled = false
        val networks = object : PackNetworks by NoNetworks {
            override fun segment(input: FloatArray): FloatArray {
                cancelled = true
                return input.copyOf(SEGMENTER_SIDE * SEGMENTER_SIDE)
            }
        }
        val imaging = FakeImaging(bagPhoto())
        val stages = mutableListOf<BagScanStage>()
        assertFailsWith<CancellationException> {
            PackPipeline(imaging, networks).scan(byteArrayOf(1), { stages += it }, {}) {
                if (cancelled) throw CancellationException("cancelled")
            }
        }
        assertTrue(stages.isEmpty())
        assertNull(imaging.encoded)
    }

    @Test fun anEmptyPhotoAsksForARetakeWithoutACard() = runTest {
        val dark = PackImage(200, 150, IntArray(200 * 150) { GROUND })
        var framed = false
        val result = PackPipeline(FakeImaging(dark), SubjectIsBright()).scan(byteArrayOf(1), {}, { framed = true })
        assertNull(result.card)
        assertEquals(PackNotFound, result.moderation)
        assertFalse(framed)
    }

    @Test fun aMissingSegmenterFailsTheScan() = runTest {
        val networks = object : PackNetworks {
            override fun segment(input: FloatArray): FloatArray = throw BagScanFailure(BagScanIssue.ModelMissing)
            override fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int) = image
        }
        val failure = assertFailsWith<BagScanFailure> { PackPipeline(FakeImaging(bagPhoto()), networks).scan(byteArrayOf(1), {}, {}) }
        assertEquals(BagScanIssue.ModelMissing, failure.issue)
    }

    @Test fun platformMaskUsesUprightPhotoPixelsWithoutCallingOnnx() = runTest {
        val image = bagPhoto()
        var received: PackImage? = null
        val segmenter = PackSubjectSegmenter { source ->
            received = source
            FloatArray(source.pixels.size) { if (source.pixels[it] == BAG) 1f else 0f }
        }
        val result = PackPipeline(FakeImaging(image), NoNetworks, segmenter).scan(byteArrayOf(1), {}, {})
        assertSame(image, received)
        val corners = assertNotNull(result.frame).points
        assertTrue(abs(corners[0].first - .3f) < .03f)
        assertTrue(abs(corners[0].second - .2f) < .03f)
        assertNotNull(result.card)
    }

    @Test fun automaticProcessingConsumesIndividualSubjectsInsteadOfCombinedForeground() = runTest {
        val segmenter = object : PackSubjectSegmenter {
            override suspend fun probability(image: PackImage): FloatArray = error("Combined foreground must not be used")
            override suspend fun subjects(image: PackImage) = listOf(FloatArray(image.pixels.size) { if (image.pixels[it] == BAG) 1f else 0f })
        }
        val result = PackPipeline(FakeImaging(bagPhoto()), NoNetworks, segmenter).scan(byteArrayOf(1), {}, {})
        assertNotNull(result.card)
        assertNotNull(result.frame)
    }

    @Test fun malformedPlatformMaskFailsBeforeFittingOrEncoding() = runTest {
        val imaging = FakeImaging(bagPhoto())
        val stages = mutableListOf<BagScanStage>()
        val segmenter = PackSubjectSegmenter { FloatArray(7) }
        val failure = assertFailsWith<BagScanFailure> {
            PackPipeline(imaging, NoNetworks, segmenter).scan(byteArrayOf(1), { stages += it }, {})
        }
        assertEquals(BagScanIssue.Failed, failure.issue)
        assertTrue(stages.isEmpty())
        assertNull(imaging.encoded)
    }

    @Test fun cancellingWhilePlatformSegmentationWaitsProducesNoCard() = runTest {
        val started = CompletableDeferred<Unit>()
        val imaging = FakeImaging(bagPhoto())
        val segmenter = PackSubjectSegmenter {
            started.complete(Unit)
            awaitCancellation()
        }
        val task = async { PackPipeline(imaging, NoNetworks, segmenter).scan(byteArrayOf(1), {}, {}) }
        started.await()
        task.cancelAndJoin()
        assertNull(imaging.encoded)
    }

    @Test fun inpaintingSendsChannelsAndKnownMaskAndKeepsAlpha() {
        var sent: Pair<ByteArray, ByteArray>? = null
        val networks = object : PackNetworks {
            override fun segment(input: FloatArray) = input
            override fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int): ByteArray {
                sent = image to known
                return ByteArray(image.size) { 0x10 }
            }
        }
        val image = PackImage(2, 1, intArrayOf(0xFF102030.toInt(), 0x80405060.toInt()))
        val result = networks.inpainted(image, booleanArrayOf(false, true))
        val (channels, known) = assertNotNull(sent)
        assertEquals(listOf(0x10, 0x40, 0x20, 0x50, 0x30, 0x60), channels.map { it.toInt() and 0xFF })
        assertEquals(listOf(255, 0), known.map { it.toInt() and 0xFF })
        assertEquals(listOf(0xFF101010.toInt(), 0x80101010.toInt()), result.pixels.toList())
    }
}

private const val GROUND = 0xFF202020.toInt()
private const val BAG = 0xFFE0C080.toInt()

/** A 400 x 300 dark table with a bright 160 x 180 bag in the middle. */
private fun bagPhoto(): PackImage {
    val width = 400
    val height = 300
    return PackImage(width, height, IntArray(width * height) {
        val x = it % width
        val y = it / width
        if (x in 120 until 280 && y in 60 until 240) BAG else GROUND
    })
}

/** Decodes every photo to [photo]; the rest as the platforms do it, but in plain Kotlin. */
private class FakeImaging(private val photo: PackImage) : PackImaging {
    var encoded: IntArray? = null
    override fun decode(photo: ByteArray, maxSide: Int) = this.photo

    override fun scaledDown(image: PackImage, maxSide: Int) = image

    override fun rectified(image: PackImage, quad: Quad, width: Int, height: Int) =
        PackImage(width, height, rectify(image.pixels, image.width, image.height, quad, width, height))

    override fun jpeg(image: PackImage, quality: Int): ByteArray {
        encoded = image.pixels.copyOf()
        return byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    }
}

/** A segmenter that sees bright pixels as the subject: the red channel of its normalised input. */
private class SubjectIsBright : PackNetworks {
    var repairs = 0
    override fun segment(input: FloatArray): FloatArray = input.copyOf(SEGMENTER_SIDE * SEGMENTER_SIDE)

    override fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int): ByteArray {
        repairs += 1
        return image
    }
}

private fun frame() = BagScanFrame(listOf(.2f to .2f, .8f to .2f, .8f to .8f, .2f to .8f))

private object NoNetworks : PackNetworks {
    override fun segment(input: FloatArray): FloatArray = error("No segmentation should run")
    override fun inpaint(image: ByteArray, known: ByteArray, width: Int, height: Int): ByteArray = error("No repair should run")
}

private object NoSubject : PackSubjectSegmenter {
    override suspend fun probability(image: PackImage): FloatArray = error("No platform segmentation should run")
}
