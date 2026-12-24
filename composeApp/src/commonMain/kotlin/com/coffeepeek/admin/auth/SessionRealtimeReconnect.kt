package com.coffeepeek.admin.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlin.random.Random

private const val FIRST_DELAY_MILLIS = 5_000L
private const val MAX_DELAY_MILLIS = 60_000L

/** Doubles from 5 to 60 seconds; the random half keeps clients from returning together after an outage. */
internal fun reconnectDelayMillis(failures: Int, random: Random = Random): Long {
    val limit = (FIRST_DELAY_MILLIS shl failures.coerceIn(0, 4)).coerceAtMost(MAX_DELAY_MILLIS)
    return random.nextLong(limit / 2, limit + 1)
}

/** Retry transport failures only while this connection still belongs to the session. */
internal suspend fun reconnectSession(
    isCurrent: () -> Boolean,
    connect: suspend (onConnected: () -> Unit) -> Unit,
    pause: suspend (failures: Int) -> Unit,
) {
    var failures = 0
    while (currentCoroutineContext().isActive && isCurrent()) {
        try {
            connect { failures = 0 }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // An ordinary transport failure may reconnect after the configured delay.
        }
        if (isCurrent()) pause(failures++)
    }
}
