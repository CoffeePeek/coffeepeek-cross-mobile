package com.coffeepeek.admin.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class ShareHelperTest {
    @Test
    fun appShareTextMatchesProductCopy() {
        assertEquals(
            "Sharing a great app that brings together coffee shops and coffee lovers — check it out: https://coffeepeek.by",
            COFFEEPEEK_SHARE_TEXT,
        )
    }
}
