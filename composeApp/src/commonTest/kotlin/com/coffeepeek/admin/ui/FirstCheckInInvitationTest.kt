package com.coffeepeek.admin.ui

import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.di.auth.AppAuthAnalytics
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.di.shop.FirstCheckInInvitation
import com.coffeepeek.feature.auth.api.AuthEntry
import com.coffeepeek.feature.auth.api.SignInMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class FirstCheckInInvitationTest {
    private val guest = RootNavigationSession(false, null, 0)
    private val account = RootNavigationSession(true, "new", 1)
    private val auth = AppAuthAnalytics(FirstCheckInInvitation::offer)

    @BeforeTest fun clean() = reset()
    @AfterTest fun reset() {
        FirstCheckInInvitation.offer(null)
        CheckInFlowHandoff.tracker = null
        Navigator.nativePendingLink.value?.let(Navigator::consumeNativeLink)
    }

    @Test fun aNewAccountOpensTheShopPickerOnce() = runTest {
        auth.signedIn("new", SignInMethod.Google, AuthEntry.Login, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertEquals(Navigator.Screen.CreateCheckIn, Navigator.nativePendingLink.value)
        assertEquals(CheckInSource.SignUp, CheckInFlowHandoff.tracker?.source)
        Navigator.consumeNativeLink(Navigator.Screen.CreateCheckIn)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(Navigator.nativePendingLink.value)
    }

    @Test fun signingInToAnExistingOrAnotherAccountOpensNothing() = runTest {
        auth.signedIn("new", SignInMethod.Password, AuthEntry.Login, accountCreated = false)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(Navigator.nativePendingLink.value)
        auth.signedIn("other", SignInMethod.Apple, AuthEntry.Register, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(Navigator.nativePendingLink.value)
        assertFalse(CheckInFlowHandoff.isFirstCheckIn)
    }

    @Test fun aLinkThatWaitedForTheSignUpWins() = runTest {
        val shop = Navigator.Screen.ShopCheckInEditor("cafe")
        Navigator.openAppLink(shop)
        auth.signedIn("new", SignInMethod.Password, AuthEntry.Register, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertEquals<Navigator.Screen?>(shop, Navigator.nativePendingLink.value)
        assertNull(CheckInFlowHandoff.tracker)
    }
}
