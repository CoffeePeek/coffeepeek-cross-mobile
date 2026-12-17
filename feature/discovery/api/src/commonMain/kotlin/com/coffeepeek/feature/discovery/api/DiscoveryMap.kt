package com.coffeepeek.feature.discovery.api

import androidx.compose.ui.unit.DpSize
import com.coffeepeek.feature.discovery.domain.model.CoffeeWave
import com.coffeepeek.feature.discovery.domain.model.Coordinates
import com.coffeepeek.feature.discovery.domain.model.MapBounds
import com.coffeepeek.feature.discovery.domain.model.MapCluster
import com.coffeepeek.feature.discovery.domain.model.MapMarker
import com.coffeepeek.feature.discovery.domain.model.MapZone

/** Public enrichment from the Shop owner; Discovery formats the hours in its presentation layer. */
data class MapShopDetails(val photoUrl: String?, val rating: Double?, val reviewCount: Int, val isOpen: Boolean, val hours: MapOpeningHours?, val coordinates: Coordinates? = null,
    val coffeeWave: CoffeeWave? = null)

data class MapOpeningHours(val isClosed: Boolean, val openTime: String? = null, val closeTime: String? = null)

interface DiscoveryShopDetails {
    suspend fun details(shopId: String): Result<MapShopDetails>
}

/** A request to bring a shop on the map into view and select it (from a shop page or a list). */
data class MapFocus(val shopId: String, val title: String, val coordinates: Coordinates)

data class MapCamera(val target: Coordinates, val zoom: Float)

/** A weighted point for a native heatmap layer; the feature owns the intensity scale. */
data class MapHeatPoint(val coordinates: Coordinates, val weight: Double)

/** What the map canvas (the application's map: MapLibre, the native iOS map) draws and obeys. */
data class MapCanvasState(
    val markers: List<MapMarker>,
    val zones: List<MapZone>,
    val selectedShopId: String?,
    /** A camera move to apply once; the canvas answers with [MapCanvasCallbacks.onCameraApplied]. */
    val camera: MapCamera?,
    /** Grows when the user asks for their position; the canvas finds it and answers with [MapCanvasCallbacks.onMyLocationFound]. */
    val myLocationRequest: Int,
    /** Read-only map preview: no attribution, automatic permission request or zones; the UI handles expansion. */
    val isPreview: Boolean = false,
    /** Android keeps the full canvas during expansion; iOS bounds its native UIView to the visible container. The host owns this policy. */
    val canvasSize: DpSize? = null,
    val clusters: List<MapCluster> = emptyList(),
    val heatmap: List<MapHeatPoint> = emptyList(),
)

class MapCanvasCallbacks(
    val onBoundsChanged: (MapBounds, Float) -> Unit,
    val onMarkerClick: (shopId: String) -> Unit,
    val onZoneClick: (zoneId: String) -> Unit,
    val onCameraApplied: () -> Unit,
    val onMyLocationFound: (Coordinates) -> Unit,
    val onLocationDenied: () -> Unit,
)
