package com.coffeepeek.admin.ui.screen.checkins

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.admin.di.shop.FirstCheckInInvitation
import com.coffeepeek.admin.notifications.StreakNotificationOpens
import com.coffeepeek.admin.ui.Navigator

/**
 * The one global create action: a guest is sent to sign in, a signed-in user gets the creation flow.
 * A streak notification and a new account open the same menu without the button.
 * [resetKey] closes an open flow when the account scope changes.
 */
@Composable
internal fun CheckInCreateHost(
    canCreate: () -> Boolean,
    resetKey: Any?,
    onShop: (slug: String?) -> Unit,
    onHomeSaved: () -> Unit = {},
    content: @Composable (onCreate: () -> Unit) -> Unit,
) {
    var showCreate by rememberSaveable(resetKey) { mutableStateOf(false) }
    var firstCheckIn by rememberSaveable(resetKey) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(resetKey) {
        StreakNotificationOpens.pending.collect { user ->
            if (user != null && resetKey is String && canCreate() && StreakNotificationOpens.consume(user)) {
                if (resetKey.equals(user, ignoreCase = true)) showCreate = true
            }
        }
    }
    LaunchedEffect(resetKey) {
        FirstCheckInInvitation.pending.collect { account ->
            if (account != null && account == resetKey && canCreate() && FirstCheckInInvitation.consume(account)) {
                firstCheckIn = true
                showCreate = true
            }
        }
    }
    val onCreate = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        Analytics.track(AnalyticsEvent.CHECK_IN_START_ATTEMPTED, "source" to "global_create")
        if (canCreate()) { firstCheckIn = false; showCreate = true }
        else { Analytics.gate("check_in"); Navigator.navigate(Navigator.Screen.Auth) }
    }
    content(onCreate)
    if (showCreate) CheckInCreateFlow(
        onDismiss = { showCreate = false },
        onShop = { slug -> showCreate = false; onShop(slug) },
        onHomeSaved = onHomeSaved,
        firstCheckIn = firstCheckIn,
    )
}
