package com.coffeepeek.feature.roaster.domain

import com.coffeepeek.feature.roaster.domain.rules.matchesRoasterName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoasterNameSearchTest {
    /** The roasters of the public catalog: all but one are written in Latin letters. */
    private val catalog = listOf("Roast", "Single Step", "The Welder Catherine", "Sorso", "Spiritus", "Manufactura", "Tasty Coffee",
        "River Roasters", "Kitchen Coffee Roasters", "Sense*", "KOF", "Embassy Roasters", "Marconi", "Marks.Coffee.Roasters.",
        "Daloni Coffee", "Submarine", "iDeal", "Kanga", "Зерно", "BlancoTi", "FORNAX coffee roasters", "Blasercafé", "LoveCoffee",
        "Lavazza", "Surf Coffee", "Yankee Sierra", "Zavod", "illy", "verlé", "Camera Obscura", "Sova Coffee Roasters")

    private fun found(query: String) = catalog.filter { matchesRoasterName(it, query) }

    @Test fun aNameTypedInCyrillicFindsTheLatinRoaster() {
        mapOf("лавацца" to "Lavazza", "сорсо" to "Sorso", "маркони" to "Marconi", "спиритус" to "Spiritus", "завод" to "Zavod",
            "блазер" to "Blasercafé", "верле" to "verlé", "канга" to "Kanga", "сова" to "Sova Coffee Roasters", "серф" to null,
            "мануфактура" to "Manufactura", "камера" to "Camera Obscura", "Форнакс" to "FORNAX coffee roasters")
            .forEach { (query, name) -> assertEquals(listOfNotNull(name), found(query), query) }
    }

    @Test fun aNameTypedInLatinFindsTheCyrillicRoaster() = assertEquals(listOf("Зерно"), found("zerno"))

    @Test fun everyWordHasToMatch() {
        assertEquals(listOf("River Roasters"), found("ривер роастерс"))
        assertTrue(found("ривер минск").isEmpty())
    }

    @Test fun theSameAlphabetAndShortTextsMatchAsTyped() {
        assertEquals(listOf("Submarine"), found("mar").filter { it == "Submarine" })
        assertTrue(found("ла").isEmpty())
        assertTrue(found("lavaza").isEmpty())
        assertEquals(catalog, found("  "))
        assertFalse(matchesRoasterName("Lavazza", "варка"))
    }
}
