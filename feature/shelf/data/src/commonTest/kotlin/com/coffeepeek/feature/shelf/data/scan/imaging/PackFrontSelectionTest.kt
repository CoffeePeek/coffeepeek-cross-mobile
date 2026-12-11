package com.coffeepeek.feature.shelf.data.scan.imaging

import com.coffeepeek.feature.shelf.domain.model.PackModerationStatus
import com.coffeepeek.feature.shelf.domain.usecase.moderate
import kotlin.math.abs
import kotlin.test.*

class PackFrontSelectionTest {
    @Test fun colourEdgesSeparateEqualLuminanceBagAndMonitor() {
        val gray = Plane(100, 100, FloatArray(10_000) { 60f })
        val rgb = RgbPlanes.of(IntArray(10_000) { if (it % 100 < 50) 0xFF3C3C3C.toInt() else 0xFF00525C.toInt() }, 100, 100)
        assertTrue(frontEdges(gray).mask.none { it })
        val edges = frontEdges(gray, rgb).mask
        assertTrue((1 until 99).count { y -> (48..51).any { edges[y * 100 + it] } } > 90)
    }

    @Test fun mergedMonitorDoesNotExtendTheBagCropToThePhotoEdge() {
        val width = 400
        val height = 500
        val subject = BooleanArray(width * height) { it % width >= 100 && it / width in 100 until 400 }
        val pixels = IntArray(subject.size) { i -> when {
            !subject[i] -> 0xFFCCCCCC.toInt()
            i % width < 280 -> 0xFF3C3C3C.toInt()
            else -> 0xFF00525C.toInt()
        } }
        val rgb = RgbPlanes.of(pixels, width, height)
        val front = assertNotNull(fitFront(subject, width, height, rgb.gray(), color = rgb))
        assertTrue(abs(front.quad.x(1) - 280) < 8, front.quad.c.toList().toString())
        assertTrue(abs(front.quad.x(2) - 280) < 8, front.quad.c.toList().toString())
        assertNotEquals(PackModerationStatus.Retake, moderate(frontQuality(front, subject, width, height)).status)
    }

    @Test fun unobservedSidesNeverReceiveHalfCreditOutsideTheImage() {
        val mask = BooleanArray(200 * 200) { it % 200 in 50..149 && it / 200 in 40..159 }
        val gray = Plane(200, 200, FloatArray(mask.size) { if (mask[it]) 60f else 200f })
        val scorer = QuadScorer(mask, 200, 200, gray)
        val outside = Quad(doubleArrayOf(-20.0, 40.0, -10.0, 40.0, -10.0, 160.0, -20.0, 160.0)).scaled(scorer.scale)
        assertEquals(0.0, scorer.sideSupport(outside, 1))
        assertEquals(Double.NEGATIVE_INFINITY, scorer.score(outside))
    }

    @Test fun unrelatedForegroundAtThePhotoBorderDoesNotMeanTheBagIsCutOff() {
        val width = 200
        val subject = BooleanArray(width * 200) { it % width < 150 && it / width in 40 until 160 }
        val gray = Plane(width, 200, FloatArray(subject.size) { if (it % width in 50..149 && subject[it]) 30f else 160f })
        val scorer = QuadScorer(subject, width, 200, gray)
        val front = FrontFit(Quad(doubleArrayOf(50.0,40.0,150.0,40.0,150.0,160.0,50.0,160.0)), scorer, "fixture")
        assertEquals(0.0, frontQuality(front, subject, width, 200).borderTouch)
    }

    @Test fun diversityKeepsASmallerFrontCandidateAndBoundsTheWork() {
        val wide = box(0.0, 100.0)
        val nearDuplicate = box(1.0, 101.0)
        val bag = box(0.0, 60.0)
        val selected = diverseQuads(listOf(wide, nearDuplicate, bag) + (1..10).map { box(it * 100.0, it * 100.0 + 60) })
        assertEquals(4, selected.size)
        assertContentEquals(wide.c, selected[0].c)
        assertContentEquals(bag.c, selected[1].c)
    }

    @Test fun linesAtDifferentAnglesAreNotDiscardedBecauseTheirOffsetsMatch() {
        val strong = HoughLine(1.5, 100.0, 100)
        val duplicate = HoughLine(1.51, 101.0, 90)
        val crossing = HoughLine(1.25, 103.0, 80)
        assertEquals(listOf(strong, crossing), dedupeHoughLines(listOf(duplicate, crossing, strong), 10.0))
    }

    private fun box(left: Double, right: Double) = Quad(doubleArrayOf(left,0.0,right,0.0,right,100.0,left,100.0))
}
