package com.coffeepeek.admin.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A system notification can open the account's global check-in creation sheet before root setup. */
object StreakNotificationOpens {
    private val request = MutableStateFlow<String?>(null)
    internal val pending = request.asStateFlow()

    fun submit(userId: String?): Boolean {
        if (userId?.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) != true) return false
        val device = NativePushBridge.state.value
        if (device.accountKnown && device.userId != null && !device.userId.equals(userId, ignoreCase = true)) return false
        request.value = userId.lowercase()
        return true
    }

    internal fun consume(userId: String): Boolean = request.compareAndSet(userId, null)
}
