package com.coffeepeek.admin.di.discovery

import kotlin.test.Test
import kotlin.test.assertEquals

class EditorialExposureTest {
    @Test fun inlineCatalogUsesTheVisibleDiscoveryVisit() {
        assertEquals("feed", editorialExposurePage("feed", "feed"))
        assertEquals("discovery", editorialExposurePage("discovery", "catalog"))
        assertEquals("editorial_collections", editorialExposurePage("editorial_collections", "catalog"))
    }

    @Test fun fallbackNeverBorrowsAnUnrelatedPage() {
        assertEquals("discovery", editorialExposurePage(null, "feed"))
        assertEquals("editorial_collections", editorialExposurePage("profile", "catalog"))
    }
}
