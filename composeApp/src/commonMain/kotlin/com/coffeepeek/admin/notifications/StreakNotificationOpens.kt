package com.coffeepeek.admin.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A system notification can open the account's global check-in creation sheet before root setup. */
object StreakNotificationOpens {
    private val request = MutableStateFlow<String?>(null)
    internal val pending = request.asStateFlow()

    fun submit(userId: String?) {
        if (userId?.matches(Regex("[0-9a-fA-F-]{36}")) == true) request.value = userId.lowercase()
    }

    internal fun consume(userId: String): Boolean = request.compareAndSet(userId, null)
}
