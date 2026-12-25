package com.coffeepeek.admin.di.shop

import com.coffeepeek.admin.analytics.CheckInKind
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.ui.Navigator

/**
 * A new account's first step: the shop picker opens once, when the registered account reaches its first screen.
 * Kept in memory only; a link or a check-in that was already started before the sign-up wins over it.
 */
internal object FirstCheckInInvitation {
    private var accountId: String? = null

    fun offer(accountId: String?) { this.accountId = accountId }

    fun take(accountId: String?): Navigator.Screen? {
        val invited = this.accountId
        this.accountId = null
        return Navigator.Screen.CreateCheckIn.takeIf { invited != null && invited == accountId }
    }

    fun start() { CheckInFlowHandoff.tracker = CheckInTracker(CheckInKind.Visit, CheckInSource.SignUp) }
}
