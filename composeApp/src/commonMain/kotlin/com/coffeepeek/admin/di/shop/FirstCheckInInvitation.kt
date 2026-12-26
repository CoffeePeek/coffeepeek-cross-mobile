package com.coffeepeek.admin.di.shop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A new account's first step: the create menu opens once, when the registered account reaches its first screen.
 * Kept in memory only; a link or a check-in that was already started before the sign-up wins over it.
 */
internal object FirstCheckInInvitation {
    private var offered: String? = null
    private val request = MutableStateFlow<String?>(null)
    val pending = request.asStateFlow()

    fun offer(accountId: String?) { offered = accountId }

    /** [accountId] became the active account; [free] is false while another destination already waits for it. */
    fun accept(accountId: String?, free: Boolean) {
        val invited = offered
        offered = null
        if (request.value != accountId) request.value = null
        if (free && invited != null && invited == accountId) request.value = accountId
    }

    fun consume(accountId: String): Boolean = request.compareAndSet(accountId, null)
}
