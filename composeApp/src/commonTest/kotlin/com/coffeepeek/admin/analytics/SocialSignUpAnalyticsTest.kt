@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.admin.analytics

import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SocialSignUpAnalyticsTest {
    @Test fun onlyConfirmedNewSocialAccountsCountAsRegistrations() = runTest {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(AnalyticsConsent.Accepted), sdk)
        service.setForeground(true)
        for ((provider, entry) in listOf("google" to "register", "apple" to "login")) {
            service.signedIn(provider, provider, entry, null, accountCreated = true)
            runCurrent()
            service.signedIn(provider, provider, entry, null)
            runCurrent()
        }
        val signUps = sdk.events.filter { it.first == "sign_up_completed" }.map { it.second["method"] }
        assertEquals(listOf<Any?>("google", "apple"), signUps)
        assertEquals(4, sdk.events.count { it.first == "sign_in_completed" })
    }

    @Test fun socialRegistrationDoesNotBypassTheAccountPreference() = runTest {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(AnalyticsConsent.Declined), sdk)
        service.setForeground(true)
        service.signedIn("account", "apple", "register", null, accountCreated = true)
        runCurrent()
        assertTrue(sdk.events.isEmpty())
    }
}
