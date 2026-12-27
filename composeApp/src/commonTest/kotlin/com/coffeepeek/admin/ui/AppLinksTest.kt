package com.coffeepeek.admin.ui

import com.coffeepeek.admin.di.attribution.observeNativeAppLinks
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AppLinksTest {
    @Test fun routesCollectionsOnlyWithValidServerIds() {
        val id = "123456781234123412341234567890ab"
        assertEquals(Navigator.Screen.PublicCollection(id), appLinkScreen("https://coffeepeek.by/collections/$id"))
        assertEquals(Navigator.Screen.Main, appLinkScreen("https://coffeepeek.by/collections/not-an-id"))
        assertEquals(Navigator.Screen.Main, appLinkScreen("https://coffeepeek.by/collections/$id/edit"))
    }
    @Test
    fun routesPublicProfilesWithoutTreatingNicknameAsAnId() {
        assertEquals(Navigator.Screen.UserProfile("glasha"), appLinkScreen("https://coffeepeek.by/users/glasha"))
        assertEquals(Navigator.Screen.UserProfile("old-slug"), appLinkScreen("https://coffeepeek.by/users/old-slug/?from=share#profile"))
    }

    @Test
    fun routesCoffeeShopsWithTheirFullSlug() {
        val slug = "marks-prospekt-nezavisimosti-83"
        assertEquals(Navigator.Screen.ShopDetail(slug), appLinkScreen("https://coffeepeek.by/coffee-shops/$slug"))
        assertEquals(Navigator.Screen.ShopDetail(slug), appLinkScreen("https://coffeepeek.by/coffee-shops/$slug/?from=share#photos"))
        assertEquals(
            Navigator.Screen.ShopDetail("1801-kofe-pr-nezavisimosti-95"),
            appLinkScreen("https://coffeepeek.by/coffee-shops/1801-kofe-pr-nezavisimosti-95"),
        )
    }

    @Test
    fun exportedQrRoundTripsAndRoutesGuestsToTheMatchingSignIn() {
        val slug = "кава-42"
        val destination = Navigator.Screen.ShopDetail(slug, openCheckIn = true)

        assertEquals(destination, appLinkScreen(checkNotNull(shopCheckInLink(slug))))
        assertEquals(destination, destination.appLinkDestination(isLoggedIn = true))
        assertEquals(Navigator.Screen.ShopCheckInSignIn(slug), destination.appLinkDestination(isLoggedIn = false))
        assertEquals(Navigator.Screen.ShopDetail(slug), Navigator.Screen.ShopDetail(slug).appLinkDestination(isLoggedIn = false))
    }

    @Test
    fun onlyAnExplicitShopCheckInQueryOpensTheForm() {
        val shop = "https://coffeepeek.by/coffee-shops/marks"
        val regular = Navigator.Screen.ShopDetail("marks")
        assertEquals(regular, appLinkScreen("$shop?checkin=0"))
        assertEquals(regular, appLinkScreen("$shop?checkin=0&checkin=0"))
        assertEquals(Navigator.Screen.RoasterDetail("roast"), appLinkScreen("https://coffeepeek.by/roasters/roast?checkin=1"))
        assertNull(shopCheckInLink("../marks"))
        assertNull(shopCheckInLink(""))
    }

    @Test
    fun routesRoasters() {
        val roaster = Navigator.Screen.RoasterDetail("roast")
        assertEquals(roaster, appLinkScreen("https://coffeepeek.by/roasters/roast"))
        assertEquals(roaster, appLinkScreen("https://coffeepeek.by/roasters/roast/?from=share#coffee"))
    }

    @Test
    fun routesCoffeeAndExistingShopLinks() {
        assertEquals(Navigator.Screen.CoffeeDetail("ethiopia"), appLinkScreen("https://coffeepeek.by/coffees/ethiopia"))
        assertEquals(Navigator.Screen.CoffeeDetail("ethiopia"), appLinkScreen("https://coffeepeek.by/coffees/ethiopia/?from=share#photos"))
        assertEquals(Navigator.Screen.ShopDetail("1801"), appLinkScreen("https://coffeepeek.by/shops/1801"))
    }

    @Test
    fun routesSharedPostsByTheirServerId() {
        val id = "6966d36f-f903-ccf8-8009-1a651d0c58ad"
        assertEquals(Navigator.Screen.CheckInDetail(id), appLinkScreen("https://coffeepeek.by/check-ins/$id"))
        assertEquals(Navigator.Screen.CheckInDetail(id), appLinkScreen("https://coffeepeek.by/check-ins/$id/?from=share#photos"))
        val sharedId = "d672cae3-610f-199d-c7ef-b671d3dab7f7"
        assertEquals(Navigator.Screen.CheckInDetail(sharedId), appLinkScreen("https://coffeepeek.by/check-ins/$sharedId"))
    }

    @Test
    fun aPostLinkWithoutAServerIdOrWithAnActionOpensTheMainScreen() {
        for (path in listOf("not-an-id", "6966d36f", "6966d36f-f903-ccf8-8009-1a651d0c58ad-extra", "6966d36f-f903-ccf8-8009-1a651d0c58ad/edit", "..")) {
            val link = "https://coffeepeek.by/check-ins/$path"
            assertEquals(Navigator.Screen.Main, appLinkScreen(link), link)
        }
    }

    @Test
    fun rejectsInvalidSlugsAndExtraPathSegments() {
        for (path in listOf("coffee-shops", "shops", "roasters", "coffees", "users")) {
            for (slug in listOf("", ".", "..", "%2e%2e", "%20", "a%2Fb", "a%5Cb", "a%00b", "a%0Ab", "slug/extra")) {
                val link = "https://coffeepeek.by/$path/$slug"
                assertEquals(Navigator.Screen.Main, appLinkScreen(link), link)
            }
        }
    }

    @Test
    fun leavesPasswordResetLinksOnTheWebsite() {
        assertNull(appLinkScreen("https://coffeepeek.by/reset-password?token=a%2Bb%2Fc%3D%3D"))
        assertNull(appLinkScreen("https://coffeepeek.by/reset-password?token="))
        assertNull(appLinkScreen("https://coffeepeek.by/reset-password"))
        assertNull(appLinkScreen("https://coffeepeek.by/reset-password/?token=secret"))
        assertNull(appLinkScreen("https://coffeepeek.by.evil.com/reset-password?token=secret"))
        assertNull(appLinkScreen("http://coffeepeek.by/reset-password?token=secret"))
    }

    @Test
    fun routesOnlyCoffeePeekLinks() {
        assertEquals(
            Navigator.Screen.ShopDetail("marks-prospekt-nezavisimosti-83"),
            appLinkScreen("http://COFFEEPEEK.BY/coffee-shops/marks-prospekt-nezavisimosti-83"),
        )
        assertEquals(Navigator.Screen.Main, appLinkScreen("https://coffeepeek.by/"))
        assertNull(appLinkScreen("https://coffeepeek.by.evil.com/coffee-shops/marks-prospekt-nezavisimosti-83"))
        assertNull(appLinkScreen("https://coffeepeek.by@evil.com/roasters/roast"))
        assertNull(appLinkScreen("https://coffeepeek.by.evil.com/users/glasha"))
        assertNull(appLinkScreen("ftp://coffeepeek.by/users/glasha"))
    }

    @Test fun cafeQrCarriesItsCodeOnlyForAShopLink() {
        val scanned = checkNotNull(loyaltyQrLink("https://coffeepeek.by/coffee-shops/moka?checkin=1&qr=a.b-c_d"))
        assertEquals("moka" to "a.b-c_d", scanned.shopSlug to scanned.code)
        for (text in listOf("not a link", "https://example.com/coffee-shops/moka?qr=1", "https://coffeepeek.by/roasters/moka?qr=1",
            "https://coffeepeek.by/coffee-shops/moka?checkin=1", "https://coffeepeek.by/coffee-shops/moka?qr=",
            "https://coffeepeek.by/coffee-shops/moka?qr=${"x".repeat(1001)}")) assertNull(loyaltyQrLink(text), text)
    }

    @Test fun nativeLinkHandsTheCodeOverOutsideTheRoute() = runTest {
        val links = NativeLinks()
        links.ready.value = 1L
        links.start(this)
        links.pending.value = "https://coffeepeek.by/coffee-shops/moka?checkin=1&qr=code"
        runCurrent()
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("moka", openCheckIn = true)), links.destinations)
        assertEquals("code", links.scans.arrivals.value?.codeFor("moka"))
        assertNull(links.scans.arrivals.value?.codeFor("other"))
    }

    private class NativeLinks {
        val pending = MutableStateFlow<String?>(null)
        val ready = MutableStateFlow<Long?>(null)
        val destinations = mutableListOf<Navigator.Screen>()
        val scans = LoyaltyScans()
        var failures = 0

        fun start(scope: TestScope, resolve: suspend (String) -> String? = { error("Unexpected resolver") }) {
            scope.backgroundScope.launch {
                observeNativeAppLinks(ready, scans, { ready.value == it }, { failures++ }, pending, resolve, { destinations += it })
            }
        }
    }

    @Test fun nativeLaunchWaitsForSetupAndConsumesOnceAcrossOwnerChanges() = runTest {
        val links = NativeLinks()
        links.pending.value = "https://coffeepeek.by/shops/first"
        links.start(this)
        runCurrent()
        assertEquals(0, links.destinations.size)
        links.ready.value = 1L
        runCurrent()
        assertNull(links.pending.value)
        links.ready.value = 2L
        runCurrent()
        links.pending.value = "https://coffeepeek.by/coffee-shops/next?checkin=1"
        runCurrent()
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("first"),
            Navigator.Screen.ShopDetail("next", openCheckIn = true)), links.destinations)
    }

    @Test fun nativeResolvesBothAttributionFormsAndNeverOpensHomeOnFailure() = runTest {
        val links = NativeLinks()
        links.ready.value = 1L
        val code = "1234567890abcdef"
        links.start(this) { if (it == code) "/coffee-shops/real" else null }
        for (path in listOf("l/$code", "shops/placeholder?cp_link=$code", "l/INVALID", "l/not-found-1234567")) {
            links.pending.value = "https://coffeepeek.by/$path"
            runCurrent()
            assertNull(links.pending.value)
        }
        assertEquals(2, links.failures)
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("real"), Navigator.Screen.ShopDetail("real")),
            links.destinations)
    }

    @Test fun newerDirectLinkSupersedesSlowShortLink() = runTest {
        val links = NativeLinks()
        val path = CompletableDeferred<String>()
        val started = CompletableDeferred<Unit>()
        links.ready.value = 1L
        links.start(this) { started.complete(Unit); path.await() }
        links.pending.value = "https://coffeepeek.by/l/1234567890abcdef"
        runCurrent()
        assertEquals(true, started.isCompleted)
        links.pending.value = "https://coffeepeek.by/shops/new"
        runCurrent()
        assertEquals(Navigator.Screen.ShopDetail("new"), links.destinations.single())
        path.complete("/shops/old")
        runCurrent()
        assertEquals(1, links.destinations.size)
        assertEquals(0, links.failures)
    }

    @Test fun rootReplacementCancelsOldResolutionAndWaitsForNewOwner() = runTest {
        val links = NativeLinks()
        links.ready.value = 1L
        val first = CompletableDeferred<String>()
        var calls = 0
        links.start(this) { if (++calls == 1) first.await() else "/shops/current" }
        links.pending.value = "https://coffeepeek.by/l/0123456789abcdef"
        runCurrent()
        links.ready.value = null
        runCurrent()
        first.complete("/shops/stale")
        runCurrent()
        assertEquals(0, links.destinations.size)
        links.ready.value = 2L
        runCurrent()
        assertEquals(Navigator.Screen.ShopDetail("current"), links.destinations.single())
        assertNull(links.pending.value)
    }
}
