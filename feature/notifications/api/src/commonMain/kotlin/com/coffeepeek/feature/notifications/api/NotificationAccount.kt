package com.coffeepeek.feature.notifications.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The signed-in account the inbox belongs to; the application adapts its session storage to it. */
interface NotificationAccount {
    /** The id of the signed-in user, or null when nobody is signed in. */
    val userId: String?
    val sessionGeneration: Long get() = 0
    fun observeUserId(): Flow<String?>
    fun observeIdentity(): Flow<Pair<String?, Long>> = observeUserId().map { it to sessionGeneration }
}
