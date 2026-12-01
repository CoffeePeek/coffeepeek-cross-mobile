package com.coffeepeek.admin.analytics

import kotlin.test.*

class EditorialAnalyticsSchemaTest {
    private val reference = mapOf("collection_slug" to "best-filter", "published_revision" to "26c40f8b-c4fb-4dfb-934a-163b6e37081c")

    @Test fun acceptsOnlyPublishedPublicReferencesAndBoundedPositions() {
        val properties = reference + mapOf("placement" to "feed", "position" to 1)
        assertNotNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, properties))
        assertNotNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_CATALOG_OPENED, emptyMap()))
        for (extra in listOf(mapOf("title" to "private"), mapOf("url" to "https://private"))) {
            assertNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, properties + extra))
        }
        assertNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, properties + ("position" to 0)))
        assertNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, properties + ("published_revision" to "private")))
        assertNull(AnalyticsSchema.validate(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED, properties + ("collection_slug" to "https://private")))
    }

    @Test fun editorialReferencesDoNotWidenTheExistingFavoriteContract() {
        assertNull(AnalyticsSchema.validate(AnalyticsEvent.FAVORITE_ATTEMPTED, reference + ("entity_type" to "coffee_shop")))
        assertEquals("editorial_collection", analyticsPage("com.coffeepeek.admin.ui.Navigator.Screen.EditorialCollection/private-slug"))
    }
}
