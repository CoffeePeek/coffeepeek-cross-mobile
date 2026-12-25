package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.ui.Navigator
import kotlin.test.*

class CheckInShopPickerNavigationTest {
    private val opened = mutableListOf<Navigator.Screen>()
    private var closed = 0
    private var homes = 0
    private var current = true
    private val navigation = CheckInShopPickerNavigation({ current }, opened::add, { closed++ }, { homes++ })

    @AfterTest fun tearDown() { CheckInFlowHandoff.tracker = null }

    @Test fun selectionIsDeliveredOnceAndThenCloseIsIgnored() {
        navigation.select("coffee")
        navigation.select("another")
        navigation.close(back = true)
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopCheckInEditorFromPicker("coffee")), opened)
        assertEquals(0, closed)
    }

    @Test fun aDismissedHomeFormReturnsToTheShopChoiceAndASavedOneLeavesOnce() {
        navigation.home()
        navigation.homeDismissed()
        navigation.home()
        assertEquals(2, homes)
        assertEquals(0, closed)
        navigation.homeSaved()
        navigation.homeSaved()
        navigation.home()
        navigation.select("coffee")
        assertEquals(1, closed)
        assertEquals(2, homes)
        assertTrue(opened.isEmpty())
    }

    @Test fun aBagForTheShelfReplacesThePicker() {
        navigation.shelfBag()
        navigation.shelfBag()
        navigation.close(back = true)
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShelfAddBag), opened)
        assertEquals(0, closed)
    }

    @Test fun emptySelectionDoesNotConsumeTheDestination() {
        navigation.select(" ")
        navigation.select("coffee")
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopCheckInEditorFromPicker("coffee")), opened)
    }

    @Test fun explicitCloseAndBackAreTerminal() {
        navigation.close(back = false)
        navigation.close(back = true)
        navigation.select("coffee")
        assertEquals(1, closed)
        assertTrue(opened.isEmpty())
    }

    @Test fun backIsAlsoTerminal() {
        navigation.close(back = true)
        navigation.select("coffee")
        assertEquals(1, closed)
        assertTrue(opened.isEmpty())
    }

    @Test fun replacedSessionCannotSelectOrClose() {
        current = false
        navigation.select("coffee")
        navigation.close(back = true)
        assertTrue(opened.isEmpty())
        assertEquals(0, closed)
    }

    @Test fun disposedCallbackCannotSelectOrClose() {
        navigation.dispose()
        navigation.select("coffee")
        navigation.close(back = false)
        assertTrue(opened.isEmpty())
        assertEquals(0, closed)
    }
}
