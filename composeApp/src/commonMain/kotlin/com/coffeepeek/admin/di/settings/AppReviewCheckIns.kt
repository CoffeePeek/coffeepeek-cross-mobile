package com.coffeepeek.admin.di.settings

import com.coffeepeek.admin.config.AppConfig

/** Independent of analytics consent: the count stays on the device and only times the store's rating sheet. */
internal fun countCheckInForAppReview() {
    if (AppConfig.storeReviewsEnabled) recordPlatformReviewCheckIn()
}

internal expect fun recordPlatformReviewCheckIn()
