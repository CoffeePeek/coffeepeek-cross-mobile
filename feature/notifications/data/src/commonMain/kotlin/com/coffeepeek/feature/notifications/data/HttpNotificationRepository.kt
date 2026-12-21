package com.coffeepeek.feature.notifications.data

import com.coffeepeek.core.network.authorizeWhile
import com.coffeepeek.core.network.disableAuthorizationReplay
import com.coffeepeek.feature.notifications.domain.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import kotlinx.serialization.Serializable

/** The transport of the notification history, push settings and device registration. */
fun createNotificationRepository(client: HttpClient): NotificationRepository {
    return HttpNotificationRepository(client)
}

internal class HttpNotificationRepository(private val client: HttpClient) : NotificationRepository {
    private val root = "/api/v1/me/notifications"
    override suspend fun inbox(before: String?): NotificationPage {
        val page = client.get(root) {
            expectSuccess = true
            parameter("pageSize", 30)
            before?.let { parameter("before", it) }
        }.body<InboxDto>()
        return NotificationPage(page.items.map {
            Notification(it.id, it.type, it.title, it.body, it.createdAtUtc, it.readAtUtc, it.status, it.entityType, it.entityId)
        }, page.nextCursor, page.unreadCount)
    }
    override suspend fun destination(notificationId: String): NotificationTarget? {
        require(notificationId.isNotBlank() && notificationId.none { it in "/\\?#" || it.isISOControl() })
        val response = client.get("$root/$notificationId/destination") {
            expectSuccess = true
            parameter("supportsCheckInPost", true)
        }
        if (response.status == HttpStatusCode.NoContent) return null
        val target = response.body<DestinationDto>()
        return NotificationTarget(target.kind, target.value)
    }
    override suspend fun newsletterPreference(allowed: () -> Boolean): NewsletterPreference =
        client.get("$root/newsletter") {
            authorizeWhile(allowed)
            expectSuccess = true
        }.body<NewsletterDto>().toPreference()

    override suspend fun setNewsletterEnabled(enabled: Boolean, revision: String, allowed: () -> Boolean): NewsletterPreference =
        client.put("$root/newsletter") {
            authorizeWhile(allowed)
            disableAuthorizationReplay()
            expectSuccess = true
            contentType(ContentType.Application.Json)
            setBody(NewsletterWriteDto(enabled, revision))
        }.body<NewsletterDto>().toPreference()

    override suspend fun pushEnabled() = client.get("$root/push") { expectSuccess = true }.body<PushSettingsDto>().enabled
    override suspend fun setPushEnabled(enabled: Boolean) {
        client.put("$root/push") {
            expectSuccess = true; contentType(ContentType.Application.Json); setBody(PushSettingsDto(enabled))
        }.checked()
    }
    override suspend fun setCity(citySlug: String?) {
        val response = client.put("$root/city") {
            expectSuccess = true
            contentType(ContentType.Application.Json)
            setBody(CityDto(citySlug))
        }
        check(response.status == HttpStatusCode.NoContent) { "Notification city request failed" }
    }
    override suspend fun markRead(id: String) {
        client.put("$root/$id/read") { expectSuccess = true }.checked()
    }
    override suspend fun markAllRead(throughId: String) {
        client.put("$root/read") {
            expectSuccess = true; contentType(ContentType.Application.Json); setBody(ReadAllDto(throughId))
        }.checked()
    }
    override suspend fun register(installationId: String, token: String) {
        client.put("$root/devices/$installationId") { expectSuccess = true; contentType(ContentType.Application.Json)
            setBody(DeviceDto(token)) }.checked()
    }
    override suspend fun registerStreak(installationId: String, token: String, streak: StreakRegistration, allowed: () -> Boolean) {
        client.put("$root/devices/$installationId") {
            authorizeWhile(allowed)
            expectSuccess = true
            contentType(ContentType.Application.Json)
            setBody(DeviceDto(token, StreakDeviceDto(streak.platform, streak.timeZone, streak.language,
                streak.pushToStartToken, streak.activityToken, streak.activityDate)))
        }.checked()
    }
    override suspend fun streak(timeZone: String, allowed: () -> Boolean): StreakSnapshot = client.get("$root/streak") {
        authorizeWhile(allowed)
        expectSuccess = true
        parameter("timeZone", timeZone)
    }.body<StreakDto>().let { StreakSnapshot(it.days, it.checkedInToday, it.localDate, it.deadlineUnixSeconds) }
    override suspend fun remove(installationId: String) { client.delete("$root/devices/$installationId") { expectSuccess = true }.checked() }
    override suspend fun activity() { client.post("$root/activity") { expectSuccess = true }.checked() }
    private fun HttpResponse.checked() { check(status.isSuccess()) { "Notification request failed" } }
}

@Serializable private data class CityDto(val citySlug: String?)
@Serializable private data class DeviceDto(val token: String, val streak: StreakDeviceDto? = null)
@Serializable private data class StreakDeviceDto(val platform: String, val timeZone: String, val language: String,
    val pushToStartToken: String?, val activityToken: String?, val activityDate: String?)
@Serializable private data class StreakDto(val days: Int, val checkedInToday: Boolean, val localDate: String, val deadlineUnixSeconds: Long)
@Serializable private data class PushSettingsDto(val enabled: Boolean)
@Serializable private data class ReadAllDto(val throughId: String)
@Serializable private data class InboxDto(val items: List<NotificationDto>, val nextCursor: String?, val unreadCount: Int)
@Serializable private data class NotificationDto(
    val id: String, val type: String, val title: String, val body: String,
    val createdAtUtc: String, val readAtUtc: String? = null, val status: String? = null,
    val entityType: String? = null, val entityId: String? = null,
)
@Serializable private data class DestinationDto(val kind: String, val value: String)

@Serializable private data class NewsletterWriteDto(val enabled: Boolean, val revision: String)

@Serializable private data class NewsletterDto(val enabled: Boolean, val status: String, val revision: String) {
    fun toPreference(): NewsletterPreference {
        val mapped = when (status) {
            "pending_confirmation" -> NewsletterPreference.Status.PendingConfirmation
            "pending_email_verification" -> NewsletterPreference.Status.PendingEmailVerification
            "subscribed" -> NewsletterPreference.Status.Subscribed
            "unsubscribed" -> NewsletterPreference.Status.Unsubscribed
            else -> error("Unknown newsletter subscription status")
        }
        check(revision.isNotBlank() && enabled == (mapped != NewsletterPreference.Status.Unsubscribed))
        return NewsletterPreference(mapped, revision)
    }
}
