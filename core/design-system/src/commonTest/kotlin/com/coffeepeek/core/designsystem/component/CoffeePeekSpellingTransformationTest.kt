package com.coffeepeek.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.style.TextDecoration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CoffeePeekSpellingTransformationTest {
    @Test
    fun underlinesTheReportedWordWithoutChangingTextOrOffsets() {
        val note = "☕️\ncofee"
        val start = note.indexOf("cofee")
        val result = CoffeePeekSpellingTransformation(note, listOf(start until note.length), Color.Red)
            .filter(AnnotatedString(note))

        assertEquals(note, result.text.text)
        assertSame(OffsetMapping.Identity, result.offsetMapping)
        val span = result.text.spanStyles.single()
        assertEquals(start, span.start)
        assertEquals(note.length, span.end)
        assertEquals(Color.Red, span.item.color)
        assertEquals(TextDecoration.Underline, span.item.textDecoration)
    }

    @Test
    fun ignoresResultsForOldTextAndInvalidRanges() {
        val transformation = CoffeePeekSpellingTransformation("cofee", listOf(-1..2, 0..5, IntRange.EMPTY), Color.Red)

        assertTrue(transformation.filter(AnnotatedString("cofee")).text.spanStyles.isEmpty())
        val stale = CoffeePeekSpellingTransformation("cofee", listOf(0..4), Color.Red)
        assertTrue(stale.filter(AnnotatedString("coffee")).text.spanStyles.isEmpty())
    }
}
