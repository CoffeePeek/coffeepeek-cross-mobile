package com.coffeepeek.feature.discovery.domain.model

/** The same selection feeds the list, map markers, map cards and suggestions. */
data class DiscoveryCriteria(
    val text: String = "",
    val filters: DiscoveryFilters = DiscoveryFilters(),
    val origin: Coordinates? = null,
    /** The choice of a visited place: with a known position every result is ordered by the distance to it, whatever the city. */
    val nearestFirst: Boolean = false,
) {
    /** The distance is measured from the user, so it replaces the selected city. */
    fun searchQuery(page: Int = 1, pageSize: Int = 20): ShopQuery {
        val nearbyOrigin = origin?.takeIf { (filters.nearbyOnly || nearestFirst) && it.isValid }
        return ShopQuery(text, if (nearbyOrigin != null) filters.copy(cityId = null) else filters, nearbyOrigin, page, pageSize)
    }

    fun forViewport(): DiscoveryCriteria = copy(filters = filters.copy(cityId = null), nearestFirst = false)
}
