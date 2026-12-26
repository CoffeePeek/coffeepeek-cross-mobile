package com.coffeepeek.feature.discovery.impl.map

import com.coffeepeek.feature.discovery.api.MapCamera
import com.coffeepeek.feature.discovery.api.MapFocus
import com.coffeepeek.feature.discovery.api.MapShopDetails
import com.coffeepeek.feature.discovery.domain.model.DiscoveryCriteria
import com.coffeepeek.feature.discovery.domain.model.DiscoveryFilters
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.MapBounds
import com.coffeepeek.feature.discovery.domain.model.MapCluster
import com.coffeepeek.feature.discovery.domain.model.MapMarker
import com.coffeepeek.feature.discovery.domain.model.MapZone
import com.coffeepeek.feature.discovery.domain.model.ShopSummary

internal data class MapState(
    val filters: DiscoveryFilters = DiscoveryFilters(),
    val userLocation: Coordinates? = null,
    /** Shops in the settled viewport, retaining the order of surviving cards. */
    val carouselShops: List<MapMarker> = emptyList(),
    val markers: List<MapMarker> = emptyList(),
    val clusters: List<MapCluster> = emptyList(),
    val zones: List<MapZone> = emptyList(),
    val zoneGroups: List<MapZone> = emptyList(),
    val selectedShop: MapMarker? = null,
    val selectedZone: MapZone? = null,
    val details: MapShopDetails? = null,
    val cardDetails: Map<String, MapShopDetails> = emptyMap(),
    /** Cards whose details could not be read; asked again when the card is next loaded. */
    val failedCards: Set<String> = emptySet(),
    val isLoadingDetails: Boolean = false,
    val isLoading: Boolean = false,
    val viewportFailed: Boolean = false,
    /** The system will not ask for the location permission again; the notice offers «Настройки». */
    val locationSettingsNeeded: Boolean = false,
    val query: String = "",
    val nearestFirst: Boolean = false,
    val suggestions: List<ShopSummary> = emptyList(),
    val isSearchLoading: Boolean = false,
    val searchFailed: Boolean = false,
    val showSuggestions: Boolean = false,
    val activeBounds: MapBounds? = null,
    val pendingBounds: MapBounds? = null,
    val activeZoom: Float? = null,
    val pendingZoom: Float? = null,
    val isTruncated: Boolean = false,
    val myLocationRequest: Int = 0,
    val locationPermissionRequest: Int = 0,
    val camera: MapCamera? = null,
) {
    val criteria: DiscoveryCriteria get() = DiscoveryCriteria(query, filters, userLocation, nearestFirst)
    val hasCarousel: Boolean get() = selectedShop != null || carouselShops.isNotEmpty()

    fun cardDetailsOf(shopId: String): MapShopDetails? =
        cardDetails[shopId] ?: details.takeIf { selectedShop?.id == shopId }

    /** The place of a shop on this map, to come back to it later. */
    fun focusOn(shopId: String): MapFocus? = (listOfNotNull(selectedShop) + carouselShops + markers)
        .firstOrNull { it.id == shopId }?.let { MapFocus(it.id, it.title, it.coordinates) }

    /** Still unknown rather than absent: the card keeps its rows and shows placeholders in them. */
    fun isCardPending(shopId: String): Boolean = cardDetailsOf(shopId) == null && shopId !in failedCards
}

internal sealed interface MapAction {
    data class BoundsChanged(val bounds: MapBounds, val zoom: Float) : MapAction
    data class SelectMarker(val shopId: String) : MapAction
    data class SelectFromCarousel(val shopId: String) : MapAction
    data class SelectZone(val zoneId: String) : MapAction
    data object ShowZoneShops : MapAction
    data object ClearZone : MapAction
    data class SyncCriteria(val criteria: DiscoveryCriteria) : MapAction
    data class PresentationChanged(val active: Boolean) : MapAction
    data class SelectSuggestion(val shopId: String) : MapAction
    data object RequestMyLocation : MapAction
    data object Interact : MapAction
    data object RetryViewport : MapAction
    data object LocationGranted : MapAction
    data class MyLocationFound(val point: Coordinates) : MapAction
    data object LocationDenied : MapAction
    /** The system will not prompt again; the notice's only way out is the app settings screen. */
    data object LocationPermanentlyDenied : MapAction
    data object DismissLocationSettings : MapAction
    data class Focus(val focus: MapFocus) : MapAction
    data object CameraApplied : MapAction
    data class OpenShop(val shopId: String) : MapAction
}

internal sealed interface MapEvent {
    data class OpenShop(val shopId: String) : MapEvent
}
