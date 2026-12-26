package com.coffeepeek.feature.discovery.impl

import com.coffeepeek.feature.discovery.impl.ui.distanceLabelValue
import org.jetbrains.compose.resources.getString

/** "350 m", "1.2 km" in the app language: the same wording as in the shop lists. */
suspend fun discoveryDistanceText(meters: Double): String = distanceLabelValue(meters).let { getString(it.first, *it.second) }
