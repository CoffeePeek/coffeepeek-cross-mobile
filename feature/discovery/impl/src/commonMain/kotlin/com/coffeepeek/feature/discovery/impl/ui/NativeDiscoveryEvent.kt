package com.coffeepeek.feature.discovery.impl.ui

import com.coffeepeek.feature.discovery.api.MapFocus

sealed interface NativeDiscoveryEvent {
    /** [fromMap]: the host may open the page over the map instead of pushing it sideways. */
    data class OpenShop(val id: String, val mapFocus: MapFocus? = null, val fromMap: Boolean = false) : NativeDiscoveryEvent
    data class MapExpanded(val expanded: Boolean) : NativeDiscoveryEvent
    data object SignIn : NativeDiscoveryEvent
    data object AddShop : NativeDiscoveryEvent
    data object AddRoaster : NativeDiscoveryEvent
    data object Back : NativeDiscoveryEvent
    data object Close : NativeDiscoveryEvent
    data object ContinueCheckIn : NativeDiscoveryEvent
    data object FocusConsumed : NativeDiscoveryEvent
    data object OpenLocationSettings : NativeDiscoveryEvent
    data object FavoriteFeedback : NativeDiscoveryEvent
}

enum class NativeDiscoveryPermissionTarget { Search, Map }
enum class NativeDiscoveryPermissionOutcome { Granted, Denied, PermanentlyDenied }
