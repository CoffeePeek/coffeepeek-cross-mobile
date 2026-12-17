package com.coffeepeek.admin.di.ownership

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.admin.analytics.AnalyticsService
import com.coffeepeek.admin.analytics.BUSINESS_OWNERSHIP_PAGE
import com.coffeepeek.feature.ownership.domain.model.BusinessKind
import com.coffeepeek.feature.ownership.domain.model.BusinessProfile
import com.coffeepeek.feature.ownership.domain.model.ClaimSubmission
import com.coffeepeek.feature.ownership.domain.model.ProfileDraft
import com.coffeepeek.feature.ownership.domain.repository.BusinessOwnershipRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class BusinessOwnershipAnalyticsRepository(
    private val repository: BusinessOwnershipRepository,
    private val currentUserId: () -> String?,
    private val analytics: () -> AnalyticsService? = { Analytics.service },
) : BusinessOwnershipRepository by repository {
    override suspend fun submit(input: ClaimSubmission) =
        measure("submit_claim", input.kind) { repository.submit(input) }

    override suspend fun save(original: BusinessProfile, draft: ProfileDraft) =
        measure("save_profile", original.kind) { repository.save(original, draft) }

    private suspend fun <T> measure(action: String, kind: BusinessKind, operation: suspend () -> Result<T>): Result<T> {
        val userId = currentUserId() ?: return operation()
        val service = analytics()?.takeIf { it.state.value.userId == userId } ?: return operation()
        val scope = service.operationScope(BUSINESS_OWNERSHIP_PAGE)
        val properties = mapOf("business_action" to action,
            "business_kind" to if (kind == BusinessKind.CoffeeShop) "coffee_shop" else "roaster")
        val attempted = service.track(AnalyticsEvent.BUSINESS_ACTION_ATTEMPTED, properties, scope)
        val result = operation()
        currentCoroutineContext().ensureActive()
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (attempted && currentUserId() == userId) {
            val outcome = if (result.isSuccess) "success" else "failure"
            service.track(AnalyticsEvent.BUSINESS_ACTION_COMPLETED, properties + ("outcome" to outcome), scope)
        }
        return result
    }
}
