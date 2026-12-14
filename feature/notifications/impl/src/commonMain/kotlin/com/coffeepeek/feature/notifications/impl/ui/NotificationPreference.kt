package com.coffeepeek.feature.notifications.impl.ui

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.feature.notifications.api.NotificationFeature

@Composable
internal fun NotificationPreference(feature: NotificationFeature, onSignIn: () -> Unit, label: String, @Suppress("UNUSED_PARAMETER") description: String) {
    val state by feature.state.collectAsStateWithLifecycle()
    LaunchedEffect(feature, state.generation) { feature.refresh() }
    NotificationPushSettings(state, feature::setPushEnabled, feature::refresh, onSignIn, label)
    if (state.accountId != null) {
        LaunchedEffect(feature, state.generation) { feature.refreshNewsletterPreference() }
        CoffeePeekSettingsDivider()
        NotificationNewsletterSettings(state, feature::setNewsletterEnabled, feature::refreshNewsletterPreference)
    }
}
