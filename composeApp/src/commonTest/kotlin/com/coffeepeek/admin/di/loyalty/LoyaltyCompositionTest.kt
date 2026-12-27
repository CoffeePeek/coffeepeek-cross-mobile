package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.openPlainAppLink
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class LoyaltyCompositionTest {
    @Test fun accountFollowsTheSignedInPersonAndSurvivesATokenRefresh() {
        val sessions = Sessions()
        assertNull(sessions.loyaltyAccount())
        sessions.current = Session("first", userId = "guest")
        val account = sessions.loyaltyAccount()
        assertEquals("guest" to 0L, account)
        sessions.current = Session("refreshed", userId = "guest")
        assertEquals(account, sessions.loyaltyAccount())
        sessions.generation = 1
        assertNotEquals(account, sessions.loyaltyAccount())
        sessions.current = Session("unknown", userId = " ")
        assertNull(sessions.loyaltyAccount())
    }

    @Test fun cafeLinkOpensItsCheckInAndKeepsTheCodeOutOfTheRoute() {
        val scans = LoyaltyScans()
        val opened = mutableListOf<Navigator.Screen>()
        openPlainAppLink("https://coffeepeek.by/coffee-shops/moka?checkin=1&qr=secret", scans) { opened += it }
        assertEquals(listOf<Navigator.Screen>(Navigator.Screen.ShopDetail("moka", openCheckIn = true)), opened)
        assertEquals("secret", scans.arrivals.value?.codeFor("moka"))
    }

    @Test fun ordinaryLinkOffersNoCode() {
        val scans = LoyaltyScans()
        openPlainAppLink("https://coffeepeek.by/coffee-shops/moka?checkin=1", scans) {}
        assertNull(scans.arrivals.value)
    }

    private class Sessions : SessionReader {
        var current: Session? = null
        var generation = 0L
        override fun accountGeneration() = generation
        override fun peekSession() = current
        override fun isActiveSession(session: Session?) = session != null && session == current
        override fun observeSession(): Flow<Session?> = flowOf(current)
        override suspend fun getSession() = current
    }
}
