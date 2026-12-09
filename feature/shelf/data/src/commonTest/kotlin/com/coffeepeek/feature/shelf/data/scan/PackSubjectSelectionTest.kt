package com.coffeepeek.feature.shelf.data.scan

import com.coffeepeek.feature.shelf.domain.model.BagScanFailure
import com.coffeepeek.feature.shelf.domain.model.PackModerationStatus
import com.coffeepeek.feature.shelf.domain.usecase.moderate
import kotlinx.coroutines.CancellationException
import kotlin.test.*

class PackSubjectSelectionTest {
    private val width = 400
    private val height = 400
    private val person = FloatArray(width * height) { i ->
        val x = (i % width - 95) / 88.0
        val y = (i / width - 200) / 170.0
        if (x*x+y*y <= 1) 1f else 0f
    }
    private val bag = FloatArray(width * height) { if (it % width in 230 until 350 && it / width in 110 until 300) 1f else 0f }
    private val image = PackImage(width, height, IntArray(width * height) { when {
        bag[it] > .5f -> 0xFFE0C080.toInt()
        person[it] > .5f -> 0xFFB08070.toInt()
        else -> 0xFF202020.toInt()
    } })

    @Test fun aLargerPersonDoesNotReplaceTheSmallerRectangularBag() {
        assertTrue(person.count { it > .5f } > bag.count { it > .5f })
        val selected = assertNotNull(selectPackFront(image, listOf(person, bag)))
        assertTrue(selected.front.quad.x(0) > 220, selected.front.quad.c.toList().toString())
        assertFalse(selected.subject[200 * width + 95])
        assertTrue(selected.subject[200 * width + 280])
        assertNotEquals(PackModerationStatus.Retake, moderate(selected.quality).status)
    }

    @Test fun detachedObjectsAreAlsoSeparatedForASingleMaskEngine() {
        val merged = FloatArray(width * height) { maxOf(person[it], bag[it]) }
        val selected = assertNotNull(selectPackFront(image, listOf(merged)))
        assertTrue(selected.front.quad.x(0) > 220)
        assertEquals(bag.count { it > .5f }, selected.subject.count { it })
    }

    @Test fun emptyOrInvalidMasksCannotProduceAFittedCard() {
        assertNull(selectPackFront(image, emptyList()))
        assertNull(selectPackFront(image, listOf(FloatArray(width * height))))
        assertFailsWith<BagScanFailure> { selectPackFront(image, listOf(FloatArray(5))) }
        assertFailsWith<BagScanFailure> { selectPackFront(image, List(5) { bag }) }
    }

    @Test fun cancellationDuringObjectSelectionIsPreserved() {
        assertFailsWith<CancellationException> {
            selectPackFront(image, listOf(person, bag)) { throw CancellationException("Cancelled") }
        }
    }

    @Test fun objectSelectionKeepsABoundedNumberOfSubstantialRegions() {
        val regions = subjectRegions(List(4) { bag }, width)
        assertEquals(4, regions.size)
        assertTrue(regions.all { it.size == width * height })
    }
}
