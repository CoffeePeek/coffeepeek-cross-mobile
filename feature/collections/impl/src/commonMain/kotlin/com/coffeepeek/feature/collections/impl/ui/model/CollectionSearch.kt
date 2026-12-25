package com.coffeepeek.feature.collections.impl.ui.model

/** Search earns its place only once the lists no longer fit on one screen. */
private const val SearchableListCount = 8

internal fun showsCollectionSearch(count: Int, query: String): Boolean =
    count >= SearchableListCount || query.isNotEmpty()

internal fun matchesCollectionQuery(title: String, query: String): Boolean =
    title.contains(query, ignoreCase = true)
