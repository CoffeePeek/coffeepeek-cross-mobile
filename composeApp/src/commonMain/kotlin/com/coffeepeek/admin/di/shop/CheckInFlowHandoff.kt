package com.coffeepeek.admin.di.shop

import com.coffeepeek.admin.analytics.CheckInKind
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInStep
import com.coffeepeek.admin.analytics.CheckInTracker

/** One in-memory creation intent across the create button -> shop picker -> shop or home editor. */
internal object CheckInFlowHandoff {
    var tracker: CheckInTracker? = null
        set(value) { field = value; continuing = false }
    private var continuing = false
    val isFirstCheckIn: Boolean get() = tracker?.source == CheckInSource.SignUp
    fun continueToShop() { continuing = true }
    fun cancelFromBack() { if (!continuing) take()?.cancel("back") }
    fun take(): CheckInTracker? = tracker?.takeIf { it.isFresh }.also { tracker = null }

    /** The shop picker is on screen: it continues the handed-over intent or starts one of its own. */
    fun enterShopPicker(source: CheckInSource = CheckInSource.Direct) {
        val current = tracker?.takeIf { it.isFresh } ?: CheckInTracker(CheckInKind.Visit, source).also { tracker = it }
        current.step(CheckInStep.Shop)
    }
}
