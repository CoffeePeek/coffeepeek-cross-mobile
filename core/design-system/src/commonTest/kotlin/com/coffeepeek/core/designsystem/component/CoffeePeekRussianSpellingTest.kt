package com.coffeepeek.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoffeePeekRussianSpellingTest {
    @Test
    fun keepsOffsetsWhileNormalizingRussianWordsAndSkippingOtherTokens() {
        val note = "☕ Превет! Тёплый кофе V60, а не тваим голасам."
        val known = setOf("теплый", "кофе", "а", "не")

        assertEquals(
            listOf("Превет", "тваим", "голасам"),
            coffeePeekRussianTypoRanges(note, known::contains).map(note::substring),
        )
    }

    @Test
    fun searchesCompleteUtf8EntriesAtBothEndsOfTheBucket() {
        val words = "голосом\nголубь\nгород\nгостевой\n".encodeToByteArray()
        for (word in listOf("голосом", "голубь", "город", "гостевой")) {
            assertTrue(words.containsCoffeePeekRussianWord(word), word)
        }
        for (word in listOf("гол", "голасам", "городской", "гусь")) {
            assertFalse(words.containsCoffeePeekRussianWord(word), word)
        }
        assertFalse(byteArrayOf().containsCoffeePeekRussianWord("город"))
    }
}
