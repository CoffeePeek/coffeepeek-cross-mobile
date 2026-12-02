package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.api.*
import kotlin.test.*

class CommunityStoryPageTest {
    @Test fun shortContentKeepsFullPhotosAndNote() {
        val card = fit("Хороший кофе", 1000.0)
        assertEquals("Хороший кофе", card.note)
        assertEquals(listOf("first", "second"), card.photos)
        assertEquals(544, card.photoHeight)
    }

    @Test fun photoRowShrinksBeforeTruncatingText() {
        val note = "a".repeat(200)
        val card = fit(note, 900.0)
        assertEquals(note, card.note)
        assertEquals(448, card.photoHeight)
    }

    @Test fun photosAreOmittedWhenThereIsNotEnoughReadableSpace() {
        val card = fit("a".repeat(1000), 500.0)
        assertTrue(card.photos.isEmpty())
        assertEquals(0, card.photoHeight)
        assertTrue(card.note.endsWith("…"))
        assertTrue(card.note.length * 2 + 28 <= 500)
    }

    @Test fun omittedPhotosGiveTheNoteMoreSpace() {
        val story = source("a".repeat(1000))
        val withPhotos = communityStoryPage(story, true, 1000.0) { it.length * 2.0 }
        val textOnly = communityStoryPage(story, false, 1000.0) { it.length * 2.0 }
        assertTrue(textOnly.note.length > withPhotos.note.length)
        assertTrue(textOnly.photos.isEmpty())
    }

    @Test fun exactFitDoesNotAddEllipsis() {
        assertEquals("a".repeat(50), fit("a".repeat(50), 128.0).note)
    }

    @Test fun emptySpaceOrWhitespaceDoesNotProduceOverflow() {
        assertEquals("", fit("long note", 0.0).note)
        assertEquals("", fit("\n ".repeat(1000), 1000.0).note)
    }

    @Test fun truncationPreservesEmojiAndCombinedCharacters() {
        for (cluster in listOf("👩🏽‍💻", "☕️", "е\u0301", "🇧🇾")) {
            val text = cluster.repeat(40)
            for (budget in 40..80) {
                val card = fit(text, budget.toDouble())
                val prefix = card.note.removeSuffix("…")
                assertTrue(card.note.endsWith("…"))
                assertEquals(0, prefix.length % cluster.length, "Split $cluster at $budget")
                assertTrue(card.note.length * 2 + 28 <= budget)
            }
        }
    }

    private fun fit(note: String, height: Double) = communityStoryPage(source(note), true, height) { it.length * 2.0 }

    private fun source(note: String) = CommunityStory("post", "Name", null, "date", "Cafe", note,
        4.7, "V60", listOf("first", "second", "third", "fourth"), "caption",
        CommunityStoryLabels("", "", "", "", "", "", "", "", "", "", "", "", "", "", ""))
}
