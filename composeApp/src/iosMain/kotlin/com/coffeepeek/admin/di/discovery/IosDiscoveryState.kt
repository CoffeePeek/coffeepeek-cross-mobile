package com.coffeepeek.admin.di.discovery

/** App-owned, Objective-C-exported rendering values; feature implementation types remain hidden. */
data class IosDiscoveryState(
    val picker: Boolean,
    val active: Boolean,
    val query: String,
    val landing: Boolean,
    val mapExpanded: Boolean,
    val roastersExpanded: Boolean,
    val showRoasterResults: Boolean,
    val canSuggestRoaster: Boolean,
    val scrollRevision: Int,
    val bottomClearance: Float,
    val loading: Boolean,
    val refreshing: Boolean,
    val loadingMore: Boolean,
    val canLoadMore: Boolean,
    val failed: Boolean,
    val loadMoreFailed: Boolean,
    val canSuggestShop: Boolean,
    val emptyReason: String?,
    val locationNotice: String?,
    val settingsNeeded: Boolean,
    val favoriteFailure: Boolean,
    val continueCheckIn: Boolean,
    val shops: List<IosDiscoveryShop>,
    val recent: List<IosDiscoveryShop>,
    val mapShops: List<IosDiscoveryShop>,
    val selectedShopId: String?,
    val suggestions: List<IosDiscoveryShop>,
    val showSuggestions: Boolean,
    val searchFailed: Boolean,
    val searchLoading: Boolean,
    val selectedZone: IosDiscoveryZone?,
    val viewportFailed: Boolean,
    val truncated: Boolean,
    val chips: List<IosDiscoveryChip>,
    val activeFilterCount: Int,
    val labels: Map<String, String>,
    val pickerResultQuery: String?,
    val pickerResultNearby: Boolean,
    /** Label key of the heading above the shops that were not visited. */
    val pickerHeading: String?,
    val pickerOffersNearest: Boolean,
    val allResultsEmpty: Boolean,
    val editorial: IosEditorialCollectionsState? = null,
    val editorialExpanded: Boolean = false,
)

data class IosDiscoveryShop(
    val id: String, val title: String, val photoUrl: String?, val address: String?,
    val rating: String?, val detail: String?, val distance: String?, val kind: String,
    val tags: List<String>, val favorite: Boolean, val favoriteBusy: Boolean,
    val favoriteLabel: String, val open: Boolean, val isNew: Boolean, val hours: String?, val decoration: IosDiscoveryShopDecoration?,
    val detailsPending: Boolean, val photoUrls: List<String>,
)

data class IosDiscoveryChip(val id: String, val title: String, val selected: Boolean)
data class IosDiscoveryZone(val title: String, val summary: String?, val count: Int)

data class IosDiscoveryShopDecoration(
    val waveLabel: String?, val ratingCount: Int, val brewMethods: List<IosDiscoveryBrewMethod>, val roasterLogos: List<String>,
)

data class IosDiscoveryBrewMethod(val name: String, val icon: platform.UIKit.UIImage?)
