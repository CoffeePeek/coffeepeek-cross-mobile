package com.coffeepeek.admin.di.notifications

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsEvent
import com.coffeepeek.admin.analytics.AnalyticsService
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.screen.contributions.ContributionKind
import com.coffeepeek.feature.contributions.domain.model.ModerationStatus
import com.coffeepeek.feature.contributions.domain.repository.ContributionsRepository
import com.coffeepeek.feature.notifications.api.NotificationDestination
import com.coffeepeek.feature.notifications.api.NotificationFeature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Notification history requests reveal all check-ins, rather than restoring the previously selected profile section. */
internal fun openNotificationDestination(screen: Navigator.Screen,
    openProfileCheckIns: () -> Unit = { Navigator.openProfileCheckIns() },
    openAppLink: (Navigator.Screen) -> Unit = Navigator::openAppLink) {
    if (screen == Navigator.Screen.ProfileTab) openProfileCheckIns() else openAppLink(screen)
}

/** Application-owned adapters between independent feature contracts and root navigation. */
internal class NotificationNavigation(
    private val notifications: NotificationFeature,
    private val contributions: ContributionsRepository,
    private val currentUserId: () -> String?,
    private val navigate: (Navigator.Screen) -> Unit,
    private val onError: suspend () -> Unit,
    private val analytics: () -> AnalyticsService? = { Analytics.service },
) {
    private val opening = Mutex()

    suspend fun open(id: String, accountId: String, generation: Long,
        source: NotificationOpenSource = NotificationOpenSource.Inbox): Boolean = opening.withLock {
        val isCurrent = { current(accountId, generation) }
        if (!isCurrent()) return@withLock false
        val service = analytics()?.takeIf { it.state.value.userId == accountId }
        val scope = service?.operationScope()
        resolveAndOpen(id, isCurrent) { type, outcome ->
            if (service != null && scope != null) {
                service.track(AnalyticsEvent.NOTIFICATION_OPENED, mapOf(
                    "open_source" to source.wire, "destination_type" to type, "open_outcome" to outcome,
                ), scope)
            }
        }
    }

    private suspend fun resolveAndOpen(id: String, isCurrent: () -> Boolean,
        record: (String, String) -> Unit): Boolean {
        var target: NotificationDestination? = null
        try {
            target = notifications.destination(id)
            val destination = screen(target, isCurrent)
            currentCoroutineContext().ensureActive()
            if (!isCurrent()) return false
            notifications.markRead(id)
            navigate(destination)
            record(target.analyticsType(), if (target == null) "fallback" else "opened")
            return true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (!isCurrent()) return false
            record(target.analyticsType(), "failed")
            onError()
            return false
        }
    }

    private fun current(accountId: String, generation: Long): Boolean =
        currentUserId() == accountId && notifications.state.value.let {
            it.accountId == accountId && it.generation == generation
        }

    private suspend fun screen(destination: NotificationDestination?, canAccess: () -> Boolean): Navigator.Screen = when (destination) {
        is NotificationDestination.Shop -> shop(destination.slug)
        is NotificationDestination.ShopChange -> changeDestination(destination.requestId, canAccess)
        is NotificationDestination.ShopSubmission -> publishedShop(destination.submissionId, canAccess)?.let(::shop)
            ?: Navigator.Screen.MyContributions(ContributionKind.Shops.name)
        NotificationDestination.RoasterSubmissions -> Navigator.Screen.MyContributions(ContributionKind.Roasters.name)
        is NotificationDestination.CheckIn -> Navigator.Screen.CheckInDetail(destination.id)
        NotificationDestination.CheckIns -> Navigator.Screen.ProfileTab
        null -> Navigator.Screen.Main
    }

    private suspend fun changeDestination(id: String, canAccess: () -> Boolean): Navigator.Screen {
        check(canAccess())
        val change = contributions.change(id).getOrThrow()
        check(canAccess())
        // A cold notification may have only the owned edit, not a public shop address.
        if (change.shopSlug.isBlank()) return Navigator.Screen.ShopChangeRequestDetail(id)
        return shop(change.shopSlug)
    }

    private fun shop(slug: String): Navigator.Screen.ShopDetail {
        require(slug.length in 1..100 && slug.matches(Regex("[a-z0-9]+(?:-[a-z0-9]+)*")))
        return Navigator.Screen.ShopDetail(slug)
    }

    private suspend fun publishedShop(id: String, canAccess: () -> Boolean): String? {
        for (status in listOf(ModerationStatus.Approved, ModerationStatus.Pending, ModerationStatus.Rejected)) {
            var page = 1
            do {
                check(canAccess())
                val result = contributions.shops(status, page, 100).getOrThrow()
                check(canAccess())
                require(result.currentPage == page && result.totalPages <= 10_000)
                result.items.firstOrNull { it.id == id }?.let { return it.publishedShopSlug }
                page++
            } while (result.hasMore)
        }
        return null
    }
}

internal enum class NotificationOpenSource(val wire: String) { Push("push"), Inbox("inbox") }

private fun NotificationDestination?.analyticsType() = when (this) {
    is NotificationDestination.Shop -> "shop"
    is NotificationDestination.ShopChange -> "shop_change"
    is NotificationDestination.ShopSubmission -> "shop_submission"
    NotificationDestination.RoasterSubmissions -> "roaster_submissions"
    is NotificationDestination.CheckIn -> "check_in"
    NotificationDestination.CheckIns -> "check_ins"
    null -> "unknown"
}
