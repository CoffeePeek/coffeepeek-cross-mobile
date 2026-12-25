package com.coffeepeek.admin.ui.screen.checkins

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.admin.analytics.CheckInKind
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.notifications.StreakNotificationOpens
import com.coffeepeek.admin.ui.Navigator

/** The one global create action: a guest is sent to sign in, a signed-in person goes straight to choosing the shop. */
@Composable
internal fun CheckInCreateHost(
    canCreate: () -> Boolean,
    userId: String?,
    content: @Composable (onCreate: () -> Unit) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(userId) {
        StreakNotificationOpens.pending.collect { user ->
            if (user != null && userId != null && canCreate() && StreakNotificationOpens.consume(user) &&
                userId.equals(user, ignoreCase = true)) openCheckInShopPicker()
        }
    }
    content {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        startCheckIn(canCreate())
    }
}

internal fun startCheckIn(canCreate: Boolean) {
    Analytics.track(AnalyticsEvent.CHECK_IN_START_ATTEMPTED, "source" to "global_create")
    if (canCreate) openCheckInShopPicker()
    else { Analytics.gate("check_in"); Navigator.navigate(Navigator.Screen.Auth) }
}

private fun openCheckInShopPicker() {
    CheckInFlowHandoff.tracker = CheckInTracker(CheckInKind.Visit, CheckInSource.Global)
    Navigator.navigate(Navigator.Screen.CreateCheckIn)
}
