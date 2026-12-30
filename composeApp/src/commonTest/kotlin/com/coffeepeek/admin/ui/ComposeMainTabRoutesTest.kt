package com.coffeepeek.admin.ui

import com.coffeepeek.admin.ui.Navigator.isHandledByRootNav
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ComposeMainTabRoutesTest {
    @Test
    fun personalTabsIncludeSearchAndMapInOrder() {
        val personal = listOf(Navigator.Screen.CommunityTab, Navigator.Screen.SearchTab, Navigator.Screen.FeedTab,
            Navigator.Screen.ProfileTab, Navigator.Screen.SettingsTab)
        assertEquals(personal, composeMainTabScreens(isLoggedIn = true, businessMode = false))
        assertEquals(personal, composeMainTabScreens(isLoggedIn = false, businessMode = false))
        assertEquals(personal, composeMainTabScreens(isLoggedIn = false, businessMode = true))
    }

    @Test
    fun searchAndMapAreInnerTabsAndBusinessTabsStayAvailable() {
        assertFalse(Navigator.Screen.SearchTab.isHandledByRootNav())
        assertFalse(Navigator.Screen.SearchGraph.isHandledByRootNav())
        assertFalse(Navigator.Screen.FeedTab.isHandledByRootNav())
        assertFalse(Navigator.Screen.FeedGraph.isHandledByRootNav())
        assertEquals(listOf(Navigator.Screen.BusinessTab, Navigator.Screen.SettingsTab),
            composeMainTabScreens(isLoggedIn = true, businessMode = true))
    }
}
