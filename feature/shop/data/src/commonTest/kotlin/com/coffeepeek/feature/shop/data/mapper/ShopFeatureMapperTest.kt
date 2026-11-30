package com.coffeepeek.feature.shop.data.mapper

import com.coffeepeek.feature.shop.data.backend.ShopCatalogItemDto
import com.coffeepeek.feature.shop.data.backend.ShopDetailsDto
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShopFeatureMapperTest {
    @Test fun detailAndPublicCardsOrderMethodsBySlugWithNameCompatibilityForOlderRows() {
        val rows = listOf("cezve" to "Турка", "future-b" to "B", "moka_pot" to "Moka", "" to "Batch Brew",
            "chemex" to "Chemex", "future-a" to "A", "aeropress" to "Аэропресс", "cold-brew" to "Cold Brew",
            "hario-v60" to "V60", "espresso" to "Эспрессо")
        val details = ShopDetailsDto(brewMethods = rows.map { (slug, name) -> ShopCatalogItemDto(name = name, slug = slug) })
        val expected = listOf("Эспрессо", "Batch Brew", "V60", "Cold Brew", "Chemex", "Аэропресс", "Moka", "Турка", "B", "A")
        assertEquals(expected, details.toFeatures().map { it.name })
        assertEquals(expected, details.toPublicSummary().brewMethods)
    }

    @Test fun fallsBackToTagsWhenShopTagsContainNoUsableNames() {
        val details = ShopDetailsDto(
            brewMethods = listOf(ShopCatalogItemDto(name = "V60", slug = "v60")),
            shopTags = Json.parseToJsonElement("""[{"id":"empty","name":" "}]"""),
            tags = Json.parseToJsonElement("""["Wi-Fi",{"title":"Можно с животными","slug":"pets"},"v60"]"""),
        )

        val features = details.toFeatures()
        assertEquals(listOf("V60", "Wi-Fi", "Можно с животными"), features.map { it.name })
        assertEquals("v60", features.first().slug)
        assertTrue(features.first().isBrewMethod)
        assertEquals("pets", features.last().slug)
        assertFalse(features.last().isBrewMethod)
    }
}
