package com.coffeepeek.core.designsystem.component

import kotlin.test.*

class CoffeePeekDeferredMenuStateTest {
    @Test fun eachOpeningRequestsFreshItemsAndLoadingDoesNotCompleteTheNativeRequest() {
        val menu = CoffeePeekDeferredMenuState<String>()
        val answers = mutableListOf<List<String>>()
        var loads = 0
        menu.request(answers::add) { loads++ }
        menu.update(null)
        assertTrue(answers.isEmpty())
        menu.update(listOf("share"))
        menu.update(listOf("edit"))
        assertEquals(listOf(listOf("share")), answers)
        menu.request(answers::add) { loads++ }
        menu.update(listOf("edit"))
        assertEquals(2, loads)
        assertEquals(listOf(listOf("share"), listOf("edit")), answers)
    }

    @Test fun replacingARequestAndDisposingTheControlCompletesEachCallbackOnce() {
        val menu = CoffeePeekDeferredMenuState<String>()
        val first = mutableListOf<List<String>>()
        val second = mutableListOf<List<String>>()
        menu.request(first::add) {}
        menu.request(second::add) {}
        assertEquals(listOf(emptyList()), first)
        menu.close()
        menu.close()
        menu.update(listOf("stale"))
        assertEquals(listOf(emptyList()), second)
        menu.request(second::add) { fail("A disposed control must not load") }
        assertEquals(listOf(emptyList(), emptyList()), second)
    }
}
