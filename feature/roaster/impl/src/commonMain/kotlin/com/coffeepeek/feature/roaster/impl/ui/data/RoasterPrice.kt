package com.coffeepeek.feature.roaster.impl.ui.data

import kotlin.math.round

/** Catalogue price text independent of the device locale: 32, 32.5, 32.05. Shared by Compose and the native bridge. */
internal fun formatRoasterPrice(price: Double): String {
    val cents = round(price * 100).toLong()
    return if (cents % 100 == 0L) "${cents / 100}"
    else "${cents / 100}.${(cents % 100).toString().padStart(2, '0').trimEnd('0')}"
}
