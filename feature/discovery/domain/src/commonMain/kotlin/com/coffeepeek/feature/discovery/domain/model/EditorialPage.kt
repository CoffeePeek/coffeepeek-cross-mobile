package com.coffeepeek.feature.discovery.domain.model

/** The cursor belongs to the server; clients must neither inspect nor construct it. */
data class EditorialPage<T>(val items: List<T>, val nextCursor: String? = null)
