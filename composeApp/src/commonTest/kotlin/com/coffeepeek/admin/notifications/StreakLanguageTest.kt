package com.coffeepeek.admin.notifications

import kotlin.test.Test
import kotlin.test.assertEquals

class StreakLanguageTest {
    @Test fun regionAndScriptTagsReduceToTheLanguageCode() {
        assertEquals("ru", streakLanguage("ru-RU"))
        assertEquals("be", streakLanguage("be_BY"))
        assertEquals("en", streakLanguage("EN"))
        assertEquals("en", streakLanguage(""))
    }
}
