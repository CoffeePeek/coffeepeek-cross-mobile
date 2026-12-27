package com.coffeepeek.admin.analytics

import com.coffeepeek.admin.di.attribution.AppAttribution
import com.coffeepeek.admin.di.attribution.SharePlacement
import com.coffeepeek.feature.attribution.api.AttributionFeature
import com.coffeepeek.feature.attribution.domain.AttributionIdentity
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class AttributionAppLinkTest {
    @Test fun webPasswordRecoveryAndExternalDomainsAreNotConsumedByTheApp() {
        AppAttribution.pending.value = null
        assertFalse(AppAttribution.open("https://coffeepeek.by/reset-password?token=private"))
        assertFalse(AppAttribution.open("https://coffeepeek.by.attacker.example/l/abcdefghijklmnop"))
        assertNull(AppAttribution.pending.value)
    }

    @Test fun everySharePlacementIsAcceptedByTheServerAndProducesATrackedLink() = runTest {
        AppAttribution.feature = ShareLinksServer
        try {
            SharePlacement.entries.forEach { placement ->
                assertEquals("Look: $TRACKED_LINK", AppAttribution.shareCaption("Look: https://coffeepeek.by/x", placement), placement.name)
            }
        } finally { AppAttribution.feature = null }
    }
}

private const val TRACKED_LINK = "https://coffeepeek.by/l/abcdefghijklmnop"

/** Mirrors AttributionRules.SharePlacements in the backend: unknown placements are answered with 400. */
private object ShareLinksServer : AttributionFeature {
    private val accepted = setOf("shop_detail", "coffee_detail", "roaster_detail", "profile", "check_in", "collection", "settings")
    override suspend fun share(canonicalPath: String, placement: String): Result<String> =
        if (placement in accepted) Result.success(TRACKED_LINK) else Result.failure(IllegalArgumentException(placement))
    override suspend fun open(code: String): Result<String> = error("Not used")
    override suspend fun visible(canonicalPath: String) = Unit
    override suspend fun sync(identity: AttributionIdentity) = Unit
    override suspend fun pause() = Unit
    override suspend fun clearAccount(resetInstallation: Boolean) = Unit
    override suspend fun recoverHandoff(token: String, transport: String) = Unit
}
