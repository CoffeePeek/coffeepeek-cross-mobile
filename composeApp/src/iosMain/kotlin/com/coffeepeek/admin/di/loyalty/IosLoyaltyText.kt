package com.coffeepeek.admin.di.loyalty

import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyText
import kotlinx.coroutines.Job

/** Swift looks [key] up in NativeLoyalty.strings; the keys are the same as in the Compose resources. */
class IosLoyaltyText(val key: String, val arguments: List<String>)

class IosLoyaltyChoice(val id: String, val title: String)

class IosLoyaltyObservation internal constructor(private val job: Job) {
    fun cancel() = job.cancel()
}

internal fun LoyaltyText.ios() = IosLoyaltyText(resource.key, args)
