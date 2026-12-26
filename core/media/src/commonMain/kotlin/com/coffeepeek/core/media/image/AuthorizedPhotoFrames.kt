package com.coffeepeek.core.media.image

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val RENEWAL_LEAD_MILLIS = 2_000L
private const val RENEWAL_RETRIES = 3

internal class AuthorizedFrame<out T : Any>(val image: T, val permission: PhotoPermission)

/**
 * Renews a photo's permission shortly before it runs out, so a photo the viewer may still see does not blink.
 * Emits null at the real deadline, and at once when access is denied or [current] no longer holds after a load.
 */
internal fun <T : Any> authorizedPhotoFrames(
    clock: PhotoCacheClock,
    current: () -> Boolean,
    load: suspend (renew: Boolean) -> AuthorizedFrame<T>,
): Flow<T?> = channelFlow<T?> {
    var expiry: Job? = null
    while (true) {
        val frame = loadFrame(clock, renewing = expiry != null, current, load)
        expiry?.cancelAndJoin()
        if (frame == null || !current()) break
        send(frame.image)
        expiry = launch {
            frame.permission.awaitRemaining(0, clock, current)
            send(null)
        }
        frame.permission.awaitRemaining(minOf(RENEWAL_LEAD_MILLIS, frame.permission.remaining(clock) / 2), clock, current)
    }
    send(null)
}.distinctUntilChanged()

/** Null means the photo cannot be shown. Only a photo that was already shown is worth retrying quietly. */
private suspend fun <T : Any> loadFrame(
    clock: PhotoCacheClock, renewing: Boolean, current: () -> Boolean, load: suspend (Boolean) -> AuthorizedFrame<T>,
): AuthorizedFrame<T>? {
    var renew = renewing
    var retries = 0
    while (current()) {
        try {
            val frame = load(renew)
            val remaining = frame.permission.remaining(clock)
            // A cached permission about to run out would show the photo only to hide it again.
            if (remaining >= RENEWAL_LEAD_MILLIS || (renew && remaining > 0)) return frame
            check(!renew) { "Photo unavailable" }
            renew = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: PhotoAccessDenied) {
            return null
        } catch (_: Exception) {
            if (!renewing || retries == RENEWAL_RETRIES) return null
            delay(1_000L * ++retries)
        }
    }
    return null
}

private suspend fun PhotoPermission.awaitRemaining(lead: Long, clock: PhotoCacheClock, current: () -> Boolean) {
    while (current()) {
        val left = remaining(clock) - lead
        if (left <= 0) return
        delay(left.coerceAtMost(1_000))
    }
}
