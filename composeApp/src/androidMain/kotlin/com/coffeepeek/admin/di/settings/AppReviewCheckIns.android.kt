package com.coffeepeek.admin.di.settings

import com.coffeepeek.admin.locator.Locator
import com.coffeepeek.feature.settings.impl.recordAppReviewCheckIn

internal actual fun recordPlatformReviewCheckIn() = recordAppReviewCheckIn(Locator.appContext)
