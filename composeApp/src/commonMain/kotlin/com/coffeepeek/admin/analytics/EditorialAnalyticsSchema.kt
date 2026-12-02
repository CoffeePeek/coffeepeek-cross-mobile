package com.coffeepeek.admin.analytics

internal val editorialAnalyticsEvents = setOf(AnalyticsEvent.EDITORIAL_COLLECTION_OPENED,
    AnalyticsEvent.EDITORIAL_CATALOG_OPENED, AnalyticsEvent.EDITORIAL_COLLECTION_SHOP_OPENED, AnalyticsEvent.EDITORIAL_COLLECTION_SHARED)

/** Only these events may identify a published public editorial revision; no titles, notes or URLs. */
internal fun validateEditorialAnalytics(event: AnalyticsEvent, properties: Map<String, Any>): Map<String, Any>? {
    val required = event.required.split(' ').filter(String::isNotEmpty).toSet()
    val allowed = required + event.optional.split(' ').filter(String::isNotEmpty)
    if (!properties.keys.containsAll(required) || properties.keys.any { it !in allowed }) return null
    if (properties.any { (key, value) -> !validEditorialProperty(key, value) }) return null
    return properties.toMap()
}

private fun validEditorialProperty(key: String, value: Any): Boolean = when (key) {
    "collection_slug", "shop_slug", "city_slug" -> value is String && value.length in 1..200 &&
        value.matches(Regex("[a-z0-9]+(?:-[a-z0-9]+)*"))
    "published_revision" -> value is String && value.matches(Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"))
    "placement" -> value in setOf("feed", "catalog", "detail")
    "position" -> (value is Int || value is Long) && (value as Number).toLong() in 1..10000
    else -> false
}
