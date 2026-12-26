package com.coffeepeek.admin.ui

import com.coffeepeek.admin.di.auth.AppAuthAnalytics
import com.coffeepeek.admin.di.shop.FirstCheckInInvitation
import com.coffeepeek.feature.auth.api.AuthEntry
import com.coffeepeek.feature.auth.api.SignInMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class FirstCheckInInvitationTest {
    private val guest = RootNavigationSession(false, null, 0)
    private val account = RootNavigationSession(true, "new", 1)
    private val auth = AppAuthAnalytics(FirstCheckInInvitation::offer)
    private val pending get() = FirstCheckInInvitation.pending.value

    @BeforeTest fun clean() = reset()
    @AfterTest fun reset() {
        FirstCheckInInvitation.offer(null)
        FirstCheckInInvitation.accept(null, free = false)
        Navigator.nativePendingLink.value?.let(Navigator::consumeNativeLink)
    }

    @Test fun aNewAccountIsInvitedToTheMenuOnce() = runTest {
        auth.signedIn("new", SignInMethod.Google, AuthEntry.Login, accountCreated = true)
        assertNull(pending)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertEquals("new", pending)
        assertFalse(FirstCheckInInvitation.consume("other"))
        assertTrue(FirstCheckInInvitation.consume("new"))
        assertFalse(FirstCheckInInvitation.consume("new"))
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(pending)
    }

    @Test fun signingInToAnExistingOrAnotherAccountOpensNothing() = runTest {
        auth.signedIn("new", SignInMethod.Password, AuthEntry.Login, accountCreated = false)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(pending)
        auth.signedIn("other", SignInMethod.Apple, AuthEntry.Register, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertNull(pending)
    }

    @Test fun aLinkThatWaitedForTheSignUpWins() = runTest {
        val shop = Navigator.Screen.ShopCheckInEditor("cafe")
        Navigator.openAppLink(shop)
        auth.signedIn("new", SignInMethod.Password, AuthEntry.Register, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        assertEquals<Navigator.Screen?>(shop, Navigator.nativePendingLink.value)
        assertNull(pending)
    }

    @Test fun signingOutDropsAnInvitationThatWasNotShown() = runTest {
        auth.signedIn("new", SignInMethod.Password, AuthEntry.Register, accountCreated = true)
        Navigator.acceptRootTransition(RootSessionTransition(guest, account))
        Navigator.acceptRootTransition(RootSessionTransition(account, guest))
        assertNull(pending)
    }
}
