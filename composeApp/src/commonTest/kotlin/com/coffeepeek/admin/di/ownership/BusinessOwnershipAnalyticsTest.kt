@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.admin.di.ownership

import com.coffeepeek.admin.analytics.AnalyticsConsent
import com.coffeepeek.admin.analytics.MemoryConsent
import com.coffeepeek.admin.analytics.RecordingTransport
import com.coffeepeek.admin.analytics.analytics
import com.coffeepeek.admin.analytics.analyticsPage
import com.coffeepeek.feature.ownership.domain.model.*
import com.coffeepeek.feature.ownership.domain.repository.BusinessOwnershipRepository
import com.coffeepeek.feature.ownership.domain.repository.OwnerShelfRepository
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BusinessOwnershipAnalyticsTest {
    @Test fun businessTabAndEditorBothRecordTheirScreen() = runTest {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(AnalyticsConsent.Accepted), sdk)
        service.setForeground(true)
        service.syncIdentity("owner")
        service.screenShown(analyticsPage("BusinessTab"), "tab")
        runCurrent()
        service.screenShown(analyticsPage("MyBusiness"), "editor")
        runCurrent()
        val screens = sdk.events.filter { it.first == "\$screen" }.map { it.second["page_type"] }
        assertEquals(listOf<Any?>("business_ownership", "business_ownership"), screens)
    }

    @Test fun claimFailureAndProfileSaveRecordBoundedOutcomes() = runTest {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(AnalyticsConsent.Accepted), sdk)
        service.setForeground(true)
        service.syncIdentity("owner")
        val repository = BusinessOwnershipAnalyticsRepository(OwnershipRepository(), { "owner" }) { service }
        val claim = ClaimSubmission(BusinessKind.Roaster, "private-slug", "private-contact", "private-evidence")
        val profile = BusinessProfile("private-id", BusinessKind.CoffeeShop, 1, "private-name")
        assertTrue(repository.submit(claim).isFailure)
        assertTrue(repository.save(profile, ProfileDraft.from(profile)).isSuccess)
        runCurrent()
        val events = sdk.events.filter { it.first.startsWith("business_action_") }.map { it.second }
        assertEquals(listOf<Any?>("submit_claim", "submit_claim", "save_profile", "save_profile"), events.map { it["business_action"] })
        assertEquals(listOf<Any?>(null, "failure", null, "success"), events.map { it["outcome"] })
        assertTrue(events.all { it["page_type"] == "business_ownership" && "private" !in it.toString() })
    }

    private class OwnershipRepository : BusinessOwnershipRepository {
        override val shelf: OwnerShelfRepository get() = error("unused")
        override suspend fun claims(page: Int): Result<BusinessPage<OwnershipClaim>> = error("unused")
        override suspend fun claim(id: String): Result<OwnershipClaim> = error("unused")
        override suspend fun businesses(kind: BusinessKind, page: Int): Result<BusinessPage<OwnedBusiness>> = error("unused")
        override suspend fun profile(kind: BusinessKind, id: String): Result<BusinessProfile> = error("unused")
        override suspend fun submit(input: ClaimSubmission): Result<OwnershipClaim> =
            Result.failure(OwnershipFailure(OwnershipProblem.Unavailable))
        override suspend fun save(original: BusinessProfile, draft: ProfileDraft): Result<BusinessProfile> =
            Result.success(original.copy(revision = original.revision + 1))
    }
}
