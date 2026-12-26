@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.admin.di.coffee

import com.coffeepeek.admin.analytics.*
import com.coffeepeek.feature.coffee.api.CoffeeContentAction
import com.coffeepeek.feature.coffee.api.CoffeeDetailSection
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class CoffeeCatalogueAnalyticsTest {
    private suspend fun kotlinx.coroutines.test.TestScope.installed(consent: AnalyticsConsent = AnalyticsConsent.Accepted): RecordingTransport {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(consent), sdk)
        service.setForeground(true)
        service.restoreConsent()
        service.syncIdentity("backend-id")
        Analytics.install(service)
        runCurrent()
        return sdk
    }

    @Test fun detailInteractionsUseExistingSectionAndActionNames() = runTest {
        val sdk = installed()
        val detail = CoffeeCatalogueAnalytics.detail()
        detail.contentInteracted(CoffeeDetailSection.SimilarCoffees, CoffeeContentAction.Select)
        detail.contentInteracted(CoffeeDetailSection.Contacts, CoffeeContentAction.Share)
        detail.contentInteracted(CoffeeDetailSection.Description, CoffeeContentAction.Close)
        runCurrent()
        val rows = sdk.events.filter { it.first == "entity_content_interacted" }.map { it.second["section"] to it.second["action"] }
        assertEquals(listOf("similar_coffees" to "select", "contacts" to "share", "description" to "close"), rows)
        assertTrue(sdk.events.all { it.second["entity_type"] == "coffee" })
    }

    @Test fun declinedConsentSuppressesDetailTelemetry() = runTest {
        val sdk = installed(AnalyticsConsent.Declined)
        CoffeeCatalogueAnalytics.detail().contentInteracted(CoffeeDetailSection.Photos, CoffeeContentAction.Open)
        runCurrent()
        assertTrue(sdk.events.isEmpty())
    }
}
