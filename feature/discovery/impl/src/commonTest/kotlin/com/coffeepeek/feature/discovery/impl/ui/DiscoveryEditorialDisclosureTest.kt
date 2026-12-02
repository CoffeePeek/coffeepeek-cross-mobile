package com.coffeepeek.feature.discovery.impl.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiscoveryEditorialDisclosureTest {
    private fun state(): DiscoveryTabState {
        return DiscoveryTabState(LazyListState(4, 28), LazyListState(2, 8), LazyListState(3, 12), mutableStateOf(false))
    }

    @Test fun openingAndClosingCatalogPreservesEachDiscoveryScrollPosition() {
        val ui = state()
        ui.openEditorial("minsk")
        assertTrue(ui.showEditorial)
        assertEquals("minsk", ui.editorialCitySlug)
        ui.closeEditorial()
        assertFalse(ui.showEditorial)
        assertEquals(4, ui.list.firstVisibleItemIndex)
        assertEquals(28, ui.list.firstVisibleItemScrollOffset)
        assertEquals(2, ui.shops.firstVisibleItemIndex)
        assertEquals(3, ui.results.firstVisibleItemIndex)
    }

    @Test fun openingCatalogClosesOtherDisclosuresWithoutSearchActions() {
        val ui = state()
        ui.showRoasters = true
        ui.mapExpanded = true
        ui.openEditorial(null)
        assertFalse(ui.showRoasters)
        assertFalse(ui.mapExpanded)
        assertTrue(ui.showEditorial)
        assertEquals(null, ui.editorialCitySlug)
    }

    @Test fun closingCatalogKeepsItsCityContextForTheExistingDestination() {
        val ui = state()
        ui.openEditorial("brest")
        ui.closeEditorial()
        assertEquals("brest", ui.editorialCitySlug)
        assertEquals(4, ui.list.firstVisibleItemIndex)
    }
}
