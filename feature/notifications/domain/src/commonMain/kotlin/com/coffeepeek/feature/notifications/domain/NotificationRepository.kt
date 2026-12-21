package com.coffeepeek.feature.notifications.domain

data class NewsletterPreference(val status: Status, val revision: String) {
    enum class Status { PendingConfirmation, PendingEmailVerification, Subscribed, Unsubscribed }
}

interface NotificationRepository {
    suspend fun newsletterPreference(allowed: () -> Boolean): NewsletterPreference
    suspend fun setNewsletterEnabled(enabled: Boolean, revision: String, allowed: () -> Boolean): NewsletterPreference
    suspend fun inbox(before: String? = null): NotificationPage
    suspend fun destination(notificationId: String): NotificationTarget?
    suspend fun pushEnabled(): Boolean
    suspend fun setPushEnabled(enabled: Boolean)
    suspend fun setCity(citySlug: String?)
    suspend fun markRead(id: String)
    suspend fun markAllRead(throughId: String)
    suspend fun register(installationId: String, token: String)
    suspend fun registerStreak(installationId: String, token: String, streak: StreakRegistration, allowed: () -> Boolean) =
        register(installationId, token)
    suspend fun streak(timeZone: String, allowed: () -> Boolean): StreakSnapshot? = null
    suspend fun remove(installationId: String)
    suspend fun activity()
}
