package com.coffeepeek.admin.di.coffee

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.analytics.*
import com.coffeepeek.feature.coffee.api.CoffeeAnalytics
import com.coffeepeek.feature.coffee.api.CoffeeContentAction
import com.coffeepeek.feature.coffee.api.CoffeeDetailAnalytics
import com.coffeepeek.feature.coffee.api.CoffeeDetailSection
import com.coffeepeek.feature.coffee.api.CoffeeExposure
import com.coffeepeek.feature.coffee.api.CoffeeScreenAnalytics

/** Consent-aware trackers over the shared analytics service. */
internal object CoffeeCatalogueAnalytics : CoffeeAnalytics {
    override fun detail(): CoffeeDetailAnalytics = CoffeeCatalogueDetailAnalytics
}

private object CoffeeCatalogueDetailAnalytics : CoffeeDetailAnalytics {
    override fun contentInteracted(section: CoffeeDetailSection, action: CoffeeContentAction) {
        Analytics.track(AnalyticsEvent.ENTITY_CONTENT_INTERACTED, "entity_type" to "coffee", "section" to section.wire(),
            "action" to action.wire())
    }
    override fun roasterOpened() = DetailEntryMemory.record(Entity.Roaster, ResultSource.Related, null)
    override fun similarOpened() = DetailEntryMemory.record(Entity.Coffee, ResultSource.Related, null)
}

private fun CoffeeDetailSection.wire() = when (this) {
    CoffeeDetailSection.Photos -> "photos"
    CoffeeDetailSection.Description -> "description"
    CoffeeDetailSection.Roaster -> "roaster"
    CoffeeDetailSection.SimilarCoffees -> "similar_coffees"
    CoffeeDetailSection.Contacts -> "contacts"
}

private fun CoffeeContentAction.wire() = when (this) {
    CoffeeContentAction.Open -> "open"
    CoffeeContentAction.Close -> "close"
    CoffeeContentAction.Select -> "select"
    CoffeeContentAction.Share -> "share"
}

internal object CoffeeCatalogueScreenAnalytics : CoffeeScreenAnalytics {
    @Composable
    override fun TrackDetail(loaded: Boolean, canonicalPath: String?) {
        TrackEntityDetail(Entity.Coffee, loaded)
        com.coffeepeek.admin.di.attribution.AttributionLoaded(canonicalPath, loaded)
    }

    @Composable
    override fun Overlay(content: @Composable () -> Unit) = AnalyticsOverlay(content)

    @Composable
    override fun exposure(modifier: Modifier, section: CoffeeExposure): Modifier {
        val (feature, placement, page) = section.tracking()
        return modifier.analyticsExposure(feature, placement, page)
    }
}

internal fun CoffeeExposure.tracking(): Triple<String, String, String> = when (this) {
    CoffeeExposure.Photos -> Triple("coffee_photos", "coffee_detail", "coffee_detail")
    CoffeeExposure.Roaster -> Triple("coffee_roaster", "coffee_detail", "coffee_detail")
    CoffeeExposure.Offers -> Triple("coffee_offers", "coffee_detail", "coffee_detail")
    CoffeeExposure.SimilarCoffees -> Triple("similar_coffees", "coffee_detail", "coffee_detail")
}
