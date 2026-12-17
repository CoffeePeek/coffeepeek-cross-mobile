package com.coffeepeek.admin.di.notifications

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.admin.notifications.NativePushBridge
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.feature.notifications.api.NotificationFeature
import com.coffeepeek.feature.notifications.data.createNotificationRepository
import com.coffeepeek.feature.notifications.impl.createNotificationFeature
import org.koin.core.module.Module

internal fun Module.registerNotifications() {
    single<NotificationFeature> {
        val feature = createNotificationFeature(
            createNotificationRepository(get<ApiClients>().client),
            SessionNotificationAccount(get()),
            NativePushBridge,
            PreferenceNotificationCity(get()),
        )
        object : NotificationFeature by feature {
            override fun onInboxOpened() {
                val accountId = feature.state.value.accountId
                Analytics.service?.takeIf { accountId != null && it.state.value.userId == accountId }
                    ?.track(AnalyticsEvent.NOTIFICATION_INBOX_OPENED, emptyMap())
                feature.onInboxOpened()
            }
        }
    }
}
