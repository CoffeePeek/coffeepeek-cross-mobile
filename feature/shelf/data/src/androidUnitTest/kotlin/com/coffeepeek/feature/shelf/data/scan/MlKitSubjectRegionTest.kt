package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.google.mlkit.vision.segmentation.subject.Subject
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.nio.FloatBuffer
import kotlin.test.*

class MlKitSubjectRegionTest {
    @Test fun objectMaskIsPlacedAtItsOwnOriginWithoutChangingOrientation() {
        val mask = FloatBuffer.wrap(floatArrayOf(.1f, .8f, .2f, .9f))
        mask.position(2)
        val placed = copySubjectRegion(mask, 2, 1, 2, 2, 5, 4)
        assertContentEquals(floatArrayOf(0f,0f,0f,0f,0f, 0f,0f,.1f,.8f,0f, 0f,0f,.2f,.9f,0f, 0f,0f,0f,0f,0f), placed)
        mask.put(0, 1f)
        assertEquals(.1f, placed[7])
        assertEquals(2, mask.position())
    }

    @Test fun invalidObjectBoundsNeverWriteAcrossTheImageOrAllocateAnOverflowedBuffer() {
        val buffer = FloatBuffer.wrap(floatArrayOf(1f, 1f, 1f, 1f))
        for ((x,y,w,h) in listOf(listOf(-1,0,2,2),listOf(0,-1,2,2),listOf(4,0,2,2),listOf(0,3,2,2),listOf(0,0,0,2))) {
            assertFailsWith<BagScanFailure> { copySubjectRegion(buffer, x,y,w,h,5,4) }
        }
        assertFailsWith<BagScanFailure> { copySubjectRegion(buffer, 0,0,2,2,Int.MAX_VALUE,Int.MAX_VALUE) }
        assertFailsWith<BagScanFailure> { copySubjectRegion(null, 0,0,2,2,5,4) }
    }

    @Test fun sdkResultObjectsRemainSeparateEvenWhenTheForegroundContainsEverything() {
        val person = Subject(FloatBuffer.wrap(floatArrayOf(1f, 1f)), null, 1, 2, 0, 0)
        val bag = Subject(FloatBuffer.wrap(floatArrayOf(.8f, .9f)), null, 1, 2, 3, 0)
        val result = SubjectSegmentationResult(listOf(person, bag), FloatBuffer.wrap(FloatArray(8) { 1f }), null)
        val masks = copySubjectMasks(result, PackImage(4, 2, IntArray(8)))
        assertEquals(2, masks.size)
        assertContentEquals(floatArrayOf(1f,0f,0f,0f,1f,0f,0f,0f), masks[0])
        assertContentEquals(floatArrayOf(0f,0f,0f,.8f,0f,0f,0f,.9f), masks[1])
    }

    @Test fun noIdentifiedObjectsDoesNotFallBackToACombinedCrop() {
        val result = SubjectSegmentationResult(emptyList<Subject>(), FloatBuffer.wrap(floatArrayOf(.1f,.8f)), null)
        assertTrue(copySubjectMasks(result, PackImage(2,1,IntArray(2))).isEmpty())
    }

    @Test fun sdkConfigurationRequestsIndividualConfidenceMasks() {
        val foregroundOnly = SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build()
        val instances = SubjectSegmenterOptions.SubjectResultOptions.Builder().enableConfidenceMask().build()
        val expected = SubjectSegmenterOptions.Builder().enableMultipleSubjects(instances).build()
        assertEquals(expected, subjectClientOptions())
        assertNotEquals(foregroundOnly, subjectClientOptions())
    }
}
