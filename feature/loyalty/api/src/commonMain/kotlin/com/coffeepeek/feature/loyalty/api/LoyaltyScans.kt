package com.coffeepeek.feature.loyalty.api

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** What a café's QR carries: the check-in link of the café and the signed code the server verifies. */
class LoyaltyQrLink(val shopSlug: String, val code: String) {
    fun belongsTo(slug: String) = shopSlug.equals(slug, ignoreCase = true)
    override fun toString() = "LoyaltyQrLink($shopSlug)"
}

/**
 * Hands the code from an opened link to that café's check-in. It lives here instead of in the route so that
 * it survives sign-in and is never saved with the navigation stack or reported with a screen name.
 * The code stays until it is used: the same link may close one check-in and open another.
 */
class LoyaltyScans(private val time: TimeSource = TimeSource.Monotonic) {
    class Scan internal constructor(val link: LoyaltyQrLink, private val receivedAt: TimeMark) {
        /** The code, only for the café it belongs to and only while it can still work. */
        fun codeFor(shopSlug: String): String? =
            link.code.takeIf { link.belongsTo(shopSlug) && receivedAt.elapsedNow() < LIFETIME }
    }

    private val latest = MutableStateFlow<Scan?>(null)
    val arrivals: StateFlow<Scan?> = latest.asStateFlow()

    fun offer(link: LoyaltyQrLink) { latest.value = Scan(link, time.markNow()) }

    /** The code has brought its result, or the server has refused it. */
    fun used(shopSlug: String) = latest.update { scan -> scan?.takeUnless { it.link.belongsTo(shopSlug) } }

    private companion object { val LIFETIME = 15.minutes }
}
