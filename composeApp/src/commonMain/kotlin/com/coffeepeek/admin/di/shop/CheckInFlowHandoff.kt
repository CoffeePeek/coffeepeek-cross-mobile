package com.coffeepeek.admin.di.shop

import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.feature.discovery.api.MapFocus

/** One in-memory creation intent across type picker -> shop picker -> editor. */
internal object CheckInFlowHandoff {
    var tracker: CheckInTracker? = null
        set(value) { field = value; continuing = false }
    private var continuing = false
    private var chosenOnMap: MapFocus? = null
    private var returning = false
    fun continueToShop(mapFocus: MapFocus? = null) {
        continuing = true
        chosenOnMap = mapFocus
        returning = false
    }
    /** The form goes back to the choice of a shop: the next picker reopens the map the shop was chosen on. */
    fun returnToPicker() { returning = true }
    fun takeMapReturn(): MapFocus? = chosenOnMap.takeIf { returning }.also {
        chosenOnMap = null
        returning = false
    }
    fun cancelFromBack() { if (!continuing) take()?.cancel("back") }
    fun take(): CheckInTracker? = tracker?.takeIf { it.isFresh }.also { tracker = null }
}
