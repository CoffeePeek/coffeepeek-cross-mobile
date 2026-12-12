package com.coffeepeek.admin.map

import android.graphics.Bitmap
import android.view.View
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconPitchAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.symbolSortKey
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

internal const val MAP_MARKER_SYMBOL_LAYER = "cp-marker-symbols"

/** Visual markers share the map renderer's camera; Views only supply touch and accessibility. */
internal class MapMarkerSymbols(private val host: View) {
    private var style: Style? = null
    private val features = linkedMapOf<String, Feature>()
    private val images = mutableMapOf<String, Bitmap>()
    private var pending = false
    private val flush = Runnable {
        pending = false
        publish()
    }

    fun attach(activeStyle: Style) {
        if (style === activeStyle) return
        clear()
        style = activeStyle
        activeStyle.addSource(GeoJsonSource(SOURCE))
        activeStyle.addLayer(SymbolLayer(MAP_MARKER_SYMBOL_LAYER, SOURCE).withProperties(
            iconImage(get("image")), iconSize(get("scale")), iconOpacity(get("alpha")),
            iconAllowOverlap(true), iconIgnorePlacement(true), symbolSortKey(get("order")),
            iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
            iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT),
        ))
    }

    fun update(spec: MapMarkerViewSpec, point: LatLng, alpha: Float, scale: Float) {
        val activeStyle = style ?: return
        val key = spec.target.key
        val image = "cp-marker:${spec.bitmap.generationId}"
        if (images[image] !== spec.bitmap) {
            activeStyle.addImage(image, spec.bitmap)
            images[image] = spec.bitmap
        }
        features[key] = Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude), null, key).apply {
            addStringProperty("image", image)
            addNumberProperty("scale", scale)
            addNumberProperty("alpha", alpha)
            addNumberProperty("order", if (spec.selected) 1 else 0)
        }
        schedule()
    }

    fun remove(key: String) {
        features.remove(key)
        // Keep the sprite until the source update has removed references to it.
        schedule()
    }

    private fun schedule() {
        if (pending) return
        pending = true
        host.postOnAnimation(flush)
    }

    private fun publish() {
        val activeStyle = style ?: return
        activeStyle.getSourceAs<GeoJsonSource>(SOURCE)?.setGeoJson(FeatureCollection.fromFeatures(features.values.toList()))
        val usedImages = features.values.map { it.getStringProperty("image") }.toSet()
        (images.keys - usedImages).forEach { image ->
            activeStyle.removeImage(image)
            images.remove(image)
        }
    }

    fun clear() {
        host.removeCallbacks(flush)
        pending = false
        style?.takeIf { it.isFullyLoaded }?.let { activeStyle ->
            activeStyle.removeLayer(MAP_MARKER_SYMBOL_LAYER)
            activeStyle.removeSource(SOURCE)
            images.keys.forEach(activeStyle::removeImage)
        }
        features.clear()
        images.clear()
        style = null
    }

    private companion object {
        const val SOURCE = "cp-marker-symbols"
    }
}
