package com.coffeepeek.feature.shelf.data.scan.imaging

import kotlin.math.abs
import kotlin.test.*

class PackBottomBoundaryTest {
    private val width = 300
    private val height = 400
    private val photo = RgbPlanes.of(IntArray(width * height) { i ->
        if (i % width in 80 until 220 && i / width in 80 until 290) 0xffc7a361.toInt() else 0xff205580.toInt()
    }, width, height)

    @Test fun monitorStripBelowBagIsRemovedEvenIfItBelongsToTheForegroundMask() {
        val (scorer, quad) = fixture(330.0)
        val refined = refineBottomBoundary(quad, scorer, photo).scaled(1 / scorer.scale)
        assertTrue(abs(refined.y(2) - 290) < 6, refined.c.toList().toString())
        assertTrue(abs(refined.y(3) - 290) < 6, refined.c.toList().toString())
        assertEquals(80.0, refined.y(0), .001)
    }
    @Test fun fittedFrontDoesNotKeepTheBlueScreenBelowThePouch() {
        val subject = BooleanArray(width * height) { it % width in 80 until 220 && it / width in 80 until 330 }
        val front = assertNotNull(fitFront(subject, width, height, photo.gray(), color = photo))
        assertTrue(abs(front.quad.y(2) - 290) < 8, front.quad.c.toList().toString())
        assertTrue(abs(front.quad.y(3) - 290) < 8, front.quad.c.toList().toString())
    }

    @Test fun trueBagEdgeWithMatchingRimIsNotTrimmedAgain() {
        val (scorer, quad) = fixture(290.0)
        assertContentEquals(quad.c, refineBottomBoundary(quad, scorer, photo).c)
    }
    @Test fun noPhotographicEdgeDoesNotInventATighterRectangle() {
        val flat = RgbPlanes.of(IntArray(width * height) { 0xffc7a361.toInt() }, width, height)
        val (scorer, quad) = fixture(330.0, flat)
        assertContentEquals(quad.c, refineBottomBoundary(quad, scorer, flat).c)
    }
    private fun fixture(bottom: Double, rgb: RgbPlanes = photo): Pair<QuadScorer, Quad> {
        val subject = BooleanArray(width * height) { it % width in 80 until 220 && it / width in 80 until bottom.toInt() }
        val scorer = QuadScorer(subject, width, height, rgb.gray(), color = rgb)
        return scorer to Quad(doubleArrayOf(80.0,80.0,220.0,80.0,220.0,bottom,80.0,bottom)).scaled(scorer.scale)
    }
}
