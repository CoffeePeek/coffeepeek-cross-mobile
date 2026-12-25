package com.coffeepeek.feature.discovery.impl.search

import com.coffeepeek.feature.discovery.domain.model.DiscoveryFilters
import com.coffeepeek.feature.discovery.domain.model.ShopKind

/** Only the filters that narrow the result: a switch that is off is not a filter. The wave is the number the requests send. */
internal fun DiscoveryFilters.analyticsValues(): Map<String, Any> = buildMap {
    if (!nearbyOnly) cityId?.let { put("city", it) }
    kind?.let { put("type", it.analyticsId) }
    listOf("isOpen" to openOnly, "isNew" to newOnly, "visitedOnly" to visitedOnly, "favoritesOnly" to favoritesOnly, "nearby" to nearbyOnly)
        .forEach { (key, enabled) -> if (enabled) put(key, true) }
    coffeeWave?.let { put("coffeeWave", it.level) }; minRating?.let { put("minRating", it) }
    listOf("roasters" to roasterIds, "beans" to beanIds, "equipments" to equipmentIds, "brewMethods" to brewMethodIds, "tags" to tagIds)
        .forEach { (key, values) -> if (values.isNotEmpty()) put(key, values) }
}

/** The keys whose value differs between the two states, sorted. */
internal fun changedFilterKeys(before: Map<String, Any>, after: Map<String, Any>): List<String> =
    (before.keys + after.keys).filter { before[it] != after[it] }.sorted()

private val ShopKind.analyticsId: String get() = when (this) { ShopKind.Specialty -> "specialty"; ShopKind.CoffeeBar -> "coffee_bar"; ShopKind.Cafe -> "cafe" }
