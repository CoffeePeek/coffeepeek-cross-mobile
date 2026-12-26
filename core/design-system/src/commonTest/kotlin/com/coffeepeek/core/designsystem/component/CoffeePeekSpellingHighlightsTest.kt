package com.coffeepeek.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoffeePeekSpellingHighlightsTest {
    @Test
    fun underlinesTheReportedWordWithoutChangingTextOrOffsets() {
        val note = "☕️\ncofee"
        val start = note.indexOf("cofee")
        val result = CoffeePeekSpellingHighlights(note, listOf(start until note.length)).rangesFor(note)
        assertEquals(start until note.length, result.single())
        assertEquals("cofee", note.substring(result.single()))
    }

    @Test
    fun ignoresResultsForOldTextAndInvalidRanges() {
        val highlights = CoffeePeekSpellingHighlights("cofee", listOf(-1..2, 0..5, IntRange.EMPTY))

        assertTrue(highlights.rangesFor("cofee").isEmpty())
        val stale = CoffeePeekSpellingHighlights("cofee", listOf(0..4))
        assertTrue(stale.rangesFor("coffee").isEmpty())
    }
}
