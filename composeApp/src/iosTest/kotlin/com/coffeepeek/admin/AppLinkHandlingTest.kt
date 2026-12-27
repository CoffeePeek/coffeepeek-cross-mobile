package com.coffeepeek.admin

import com.coffeepeek.admin.di.attribution.AppAttribution
import com.coffeepeek.admin.di.attribution.observeNativeAppLinks
import com.coffeepeek.admin.ui.NativeRootNavigationModel
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLinkHandlingTest {
    @AfterTest fun clearPendingLinks() {
        AppAttribution.pending.value = null
        Navigator.nativePendingLink.value?.let { Navigator.consumeNativeLink(it) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun swiftCallbackBeforeStartupReachesTheGuestShopInsteadOfStoppingAtAcceptance() = runTest {
        assertTrue(handleAppLink("https://coffeepeek.by/coffee-shops/1801"))
        val ready = MutableStateFlow<Long?>(null)
        backgroundScope.launch { observeNativeAppLinks(ready, LoyaltyScans(), { ready.value == it }, { error("Link failed") }) }
        runCurrent()
        assertNull(Navigator.nativePendingLink.value)
        ready.value = 1L
        runCurrent()
        val link = checkNotNull(Navigator.nativePendingLink.value)
        val model = NativeRootNavigationModel(false)
        model.confirm(model.planLink(link))
        assertEquals(Navigator.Screen.ShopDetail("1801"), model.actual.stacks[model.actual.selected].last().screen)
        assertTrue(Navigator.consumeNativeLink(link))
        assertNull(AppAttribution.pending.value)
        assertTrue(handleAppLink("https://coffeepeek.by/shops/another"))
        runCurrent()
        assertEquals(Navigator.Screen.ShopDetail("another"), Navigator.nativePendingLink.value)
    }

    @Test
    fun acceptsEveryPublicContentLinkIncludingPosts() {
        val paths = listOf(
            "",
            "check-ins/d672cae3-610f-199d-c7ef-b671d3dab7f7",
            "coffee-shops/1801",
            "shops/1801",
            "roasters/roast",
            "coffees/ethiopia",
            "users/glasha",
            "collections/123456781234123412341234567890ab",
            "picks/best-filter",
            "l/1234567890abcdef",
        )
        for (path in paths) assertTrue(handleAppLink("https://coffeepeek.by/$path"), path)
    }

    @Test
    fun rejectsOtherDomainsAndWebPasswordRecovery() {
        assertFalse(handleAppLink("https://coffeepeek.by.evil.com/check-ins/d672cae3-610f-199d-c7ef-b671d3dab7f7"))
        assertFalse(handleAppLink("https://coffeepeek.by/reset-password?token=example"))
        assertFalse(handleAppLink("coffeepeek://unknown"))
        assertNull(AppAttribution.pending.value)
    }
}
