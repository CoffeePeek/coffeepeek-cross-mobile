package com.coffeepeek.feature.discovery.domain.model

data class MapBounds(val minLat: Double, val minLon: Double, val maxLat: Double, val maxLon: Double)

/** A shop on the map; the optional wave is shown on its card. */
data class MapMarker(val id: String, val title: String, val coordinates: Coordinates, val kind: ShopKind = ShopKind.CoffeeBar, val zoneId: String? = null,
    val coffeeWave: CoffeeWave? = null)

/** A coffee zone: a named area with its shop count, drawn as [polygon] or, without one, as a circle of [radiusMeters]. */
data class MapZone(
    val id: String,
    val name: String,
    val description: String,
    val color: String?,
    val center: Coordinates,
    val radiusMeters: Double,
    val shopCount: Int,
    val polygon: List<Coordinates> = emptyList(),
)

data class MapCluster(val id: String, val coordinates: Coordinates, val count: Int, val bounds: MapBounds)

data class MapContent(
    val markers: List<MapMarker> = emptyList(),
    val zones: List<MapZone> = emptyList(),
    val isTruncated: Boolean = false,
    val clusters: List<MapCluster> = emptyList(),
)
