@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
package com.coffeepeek.admin.di.shop

import com.coffeepeek.admin.analytics.*
import com.coffeepeek.feature.shop.api.*
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInCreationUnconfirmed
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInLimit
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInRejection
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInPhotoUploadFailure
import kotlinx.coroutines.test.*
import kotlin.test.*

class AppShopAnalyticsTest {
    @Test fun photoFailureKeepsItsStageAndSafeNetworkCategory() = runTest {
        val sdk = startAnalytics()
        val form = AppShopCheckInAnalytics { true }
        form.opened()
        form.submitted()
        form.failed(ShopCheckInPhotoUploadFailure(java.io.IOException("private upload URL")))
        runCurrent()
        val failure = sdk.events.single { it.first == "check_in_failed" }.second
        assertEquals("photo_upload", failure["stage"])
        assertEquals("network", failure["error_category"])
        assertTrue(sdk.events.none { "private upload URL" in it.second.toString() })
    }
    @Test fun detailActionsUseTheExistingSchemaAndRelatedEntry() = runTest {
        val sdk = startAnalytics()
        AppShopAnalytics.action(ShopActionMetric.Directions)
        AppShopAnalytics.action(ShopActionMetric.ShowOnMap)
        AppShopAnalytics.action(ShopActionMetric.PhoneCall)
        AppShopAnalytics.content(ShopContentMetric.Hours, ShopContentAction.Close)
        AppShopAnalytics.content(ShopContentMetric.Roasters, ShopContentAction.Select)
        AppShopAnalytics.content(ShopContentMetric.Similar, ShopContentAction.Select)
        runCurrent()
        val actions = sdk.events.filter { it.first == "shop_action_clicked" }.map { it.second }
        assertEquals(listOf("mobile_actions", "shop_detail", "shop_contacts"), actions.map { it["entry_point"] })
        assertEquals(listOf("directions", "directions", "phone_call"), actions.map { it["action"] })
        assertEquals("related", DetailEntryMemory.consume(Entity.Shop)["entry_point"])
        assertEquals(3, sdk.events.count { it.first == "shop_content_interacted" })
    }

    @Test fun checkInStartIsNotCountedTwiceInTheGlobalCreateFlow() = runTest {
        val sdk = startAnalytics()
        CheckInFlowHandoff.tracker = CheckInTracker(CheckInKind.Visit, CheckInSource.Global)
        AppShopAnalytics.checkInStarted(authenticated = true)
        runCurrent()
        assertTrue(sdk.events.none { it.first == "check_in_start_attempted" || it.first == "shop_action_clicked" })
        assertNotNull(CheckInFlowHandoff.tracker)
        CheckInFlowHandoff.take()
        AppShopAnalytics.checkInStarted(authenticated = true)
        runCurrent()
        assertEquals(1, sdk.events.count { it.first == "check_in_start_attempted" })
    }

    @Test fun formKeepsTheGlobalFlowAndStopsAfterItsSingleSave() = runTest {
        val sdk = startAnalytics()
        CheckInFlowHandoff.tracker = CheckInTracker(CheckInKind.Visit, CheckInSource.Global)
        val form = AppShopCheckInAnalytics { true }
        form.opened()
        form.field(ShopCheckInField.RatingCoffee)
        form.submitted()
        form.saved(public = false, hasPhotos = true)
        form.cancelled()
        runCurrent()
        val saved = sdk.events.single { it.first == "check_in_saved" }.second
        assertEquals("global_create", saved["source"])
        assertEquals("Private", saved["visibility"])
        assertEquals(true, saved["has_photos"])
        assertEquals(1, sdk.events.count { it.first == "check_in_flow_started" })
        assertTrue(sdk.events.none { it.first == "check_in_cancelled" })
    }

    @Test fun aServerRefusalIsReportedWithItsReasonInsteadOfUnknown() = runTest {
        val sdk = startAnalytics()
        val form = AppShopCheckInAnalytics { true }
        form.opened()
        form.submitted()
        form.failed(ShopCheckInRejection(400, null, ShopCheckInLimit.SameShop))
        form.failed(ShopCheckInRejection(503, null))
        form.failed(ShopCheckInCreationUnconfirmed())
        runCurrent()
        val refusal = sdk.events.single { it.first == "check_in_validation_failed" }.second
        assertEquals("server", refusal["validation_source"])
        val failures = sdk.events.filter { it.first == "check_in_failed" }.map { it.second }
        assertEquals(listOf("server", "network"), failures.map { it["error_category"] })
        assertEquals(listOf(503, null), failures.map { it["status_code"] })
    }

    @Test fun revokedSessionAndDeclinedConsentDoNotReportFormWrites() = runTest {
        val sdk = startAnalytics()
        var current = true
        val form = AppShopCheckInAnalytics { current }
        form.opened()
        current = false
        form.submitted()
        form.saved(false, false)
        Analytics.service!!.setConsent(AnalyticsConsent.Declined)
        AppShopAnalytics.action(ShopActionMetric.Share)
        runCurrent()
        assertTrue(sdk.events.none { it.first in setOf("check_in_saved", "check_in_submit_attempted", "shop_action_clicked") })
    }
}

private suspend fun TestScope.startAnalytics(): RecordingTransport {
    val sdk = RecordingTransport()
    val service = analytics(MemoryConsent(AnalyticsConsent.Accepted), sdk)
    service.setForeground(true)
    service.restoreConsent()
    service.syncIdentity("fixture-owner")
    service.screenShown("shop_detail", "fixture-visit")
    Analytics.install(service)
    CheckInFlowHandoff.tracker = null
    return sdk
}
