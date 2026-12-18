package com.coffeepeek.admin.di.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class BrewMethodLabelTest {
    @Test
    fun aRecordedMethodKeepsItsCatalogNameAndAnUnknownOneIsShownAsStored() {
        assertEquals("Hario V60", "hario-v60".methodLabel("Другое"))
        assertEquals("future-method", "future-method".methodLabel("Другое"))
    }

    @Test
    fun previousCodesUseTheirFallbackNames() {
        assertEquals("Другое", "other".methodLabel("Другое"))
        assertEquals("Pour over", "pour_over".methodLabel("Другое"))
    }
}
