package com.coffeepeek.feature.notifications.impl

import com.coffeepeek.feature.notifications.api.*
import com.coffeepeek.feature.notifications.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationPresenterTest {
    @Test fun anUncertainNewsletterWriteOnlyReloadsAndRejectsThePreviouslyDisplayedRevision() = runTest {
        val account = Account()
        val repository = Repository()
        var reads = 0
        val writes = mutableListOf<String>()
        repository.readNewsletter = {
            val read = ++reads
            NewsletterPreference(NewsletterPreference.Status.PendingConfirmation, "r$read")
        }
        repository.writeNewsletter = { _, revision -> writes += revision; error("lost response or conflict") }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.refreshNewsletterPreference(); runCurrent()
        feature.setNewsletterEnabled(true, "r1"); runCurrent()

        assertEquals(listOf("r1"), writes)
        assertEquals(2, reads)
        assertEquals("r2", feature.state.value.newsletterRevision)
        assertEquals(NotificationSettingsError.SaveFailed, feature.state.value.newsletterError)
        feature.setNewsletterEnabled(true, "r1"); runCurrent()
        assertEquals(listOf("r1"), writes)
    }

    @Test fun aRevisionFromAPreviousLoginCannotBeUsedForTheSameAccount() = runTest {
        val account = Account()
        val repository = Repository()
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.refreshNewsletterPreference(); runCurrent()
        assertEquals("r1", feature.state.value.newsletterRevision)
        account.generation++
        feature.setNewsletterEnabled(true, "r1"); runCurrent()
        assertEquals(NotificationNewsletterStatus.PendingConfirmation, feature.state.value.newsletterStatus)
    }

    @Test fun newsletterAuthorizationLeaseClosesImmediatelyOnAccountReplacement() = runTest {
        val account = Account()
        val repository = Repository()
        val started = CompletableDeferred<() -> Boolean>()
        repository.checkNewsletterLease = { started.complete(it); awaitCancellation() }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.refreshNewsletterPreference(); runCurrent()
        feature.setNewsletterEnabled(true, "r1"); runCurrent()
        val lease = started.await()
        assertTrue(lease())
        account.user.value = "bob"
        assertFalse(lease())
    }

    @Test fun lateDestinationCannotCrossAnAccountChange() = runTest {
        val account = Account()
        val repository = Repository()
        val release = CompletableDeferred<Unit>()
        repository.target = { release.await(); NotificationTarget("Shop", "alice-cafe") }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        val result = async { feature.destination("notice") }
        runCurrent()
        account.user.value = "bob"
        runCurrent()
        release.complete(Unit)
        assertNull(result.await())
    }

    @Test fun openingAnOlderPushCanMarkAnIdOutsideTheLoadedPageRead() = runTest {
        val account = Account()
        val repository = Repository()
        val read = mutableListOf<String>()
        repository.markReadHandler = { read += it }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        feature.markRead("older-push")
        runCurrent()
        assertEquals(listOf("older-push"), read)
        assertEquals("first", feature.state.value.items.single().id)
    }

    @Test fun simultaneousVisibleNotificationsAreAllMarkedRead() = runTest {
        val account = Account(); val repository = Repository()
        val read = mutableListOf<String>()
        val releaseFirst = CompletableDeferred<Unit>()
        repository.page = {
            NotificationPage(listOf("first", "second", "third").map { id ->
                entry(id).copy(readAtUtc = if (id in read) "2026-10-21T09:00:00Z" else null)
            }, null, 3 - read.size)
        }
        repository.markReadHandler = { id ->
            if (id == "first") releaseFirst.await()
            read += id
        }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.markRead("first"); runCurrent()
        feature.markRead("second"); feature.markRead("third")
        releaseFirst.complete(Unit); runCurrent()
        assertEquals(listOf("first", "second", "third"), read)
        assertEquals(0, feature.state.value.unreadCount)
        assertTrue(feature.state.value.items.all { it.read })
    }

    @Test fun queuedReadsDoNotCrossAnAccountChange() = runTest {
        val account = Account(); val repository = Repository()
        val releaseFirst = CompletableDeferred<Unit>()
        val read = mutableListOf<String>()
        repository.markReadHandler = { id ->
            if (id == "first") releaseFirst.await()
            read += id
        }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.markRead("first"); runCurrent()
        feature.markRead("second")
        account.user.value = "bob"; runCurrent()
        releaseFirst.complete(Unit); runCurrent()
        assertFalse("second" in read)
        assertEquals("bob", feature.state.value.accountId)
    }

    @Test fun cancellationDuringDestinationLookupIsNotConvertedIntoAnUnsupportedTarget() = runTest {
        val account = Account()
        val repository = Repository()
        repository.target = { throw CancellationException("cancelled") }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        assertFailsWith<CancellationException> { feature.destination("notice") }
    }

    @Test fun onlyCurrentAccountTokenIsRegisteredAndLogoutClearsInbox() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        platform.mutable.update { it.copy(userId = "bob", token = "old-token") }; runCurrent()
        assertTrue(repository.registrations.isEmpty())
        platform.mutable.update { it.copy(userId = "alice", token = "alice-token") }; runCurrent()
        assertEquals(listOf("alice-token"), repository.registrations)
        assertEquals("first", feature.state.value.items.single().id)
        feature.beforeLogout(); runCurrent()
        assertNull(feature.state.value.accountId)
        assertTrue(feature.state.value.items.isEmpty())
        assertNull(platform.state.value.userId)
        feature.foreground(); runCurrent()
        assertEquals(listOf("alice-token"), repository.registrations)
        assertEquals(1, repository.removals)
    }

    @Test fun aRefreshQueuedDuringAFailedMarkReadIsServedAndTheFailureStaysVisible() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        val release = CompletableDeferred<Unit>()
        repository.markReadHandler = { release.await(); error("offline") }
        val before = repository.inboxCalls
        feature.markRead("first"); runCurrent()
        // A push arrives while the write is running: the refresh is only queued.
        platform.mutable.update { it.copy(notificationRevision = 1) }; runCurrent()
        assertEquals(before, repository.inboxCalls)
        release.complete(Unit); runCurrent()
        assertEquals(before + 1, repository.inboxCalls)
        assertEquals(NotificationInboxError.MarkReadFailed, feature.state.value.error)
        assertFalse(feature.state.value.markingRead)
    }

    @Test fun aFailedMarkAllReadWithoutAQueuedRefreshDoesNotReloadTheInbox() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        repository.markAllReadHandler = { error("offline") }
        val before = repository.inboxCalls
        feature.markAllRead(); runCurrent()
        assertEquals(before, repository.inboxCalls)
        assertEquals(NotificationInboxError.MarkReadFailed, feature.state.value.error)
    }

    @Test fun aRefreshQueuedForAnOldAccountIsNotServedAfterTheAccountChanged() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        val release = CompletableDeferred<Unit>()
        repository.markReadHandler = { release.await(); error("offline") }
        feature.markRead("first"); runCurrent()
        platform.mutable.update { it.copy(notificationRevision = 1) }; runCurrent()
        account.user.value = "bob"; runCurrent()
        val afterSwitch = repository.inboxCalls
        release.complete(Unit); runCurrent()
        assertEquals(afterSwitch, repository.inboxCalls)
        assertNull(feature.state.value.error)
    }

    @Test fun loginAndForegroundPreserveDisabledPushWithoutRequestingPermission() = runTest {
        val account = Account(); val repository = Repository().apply { enabled = false }; val platform = Platform()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.foreground(); runCurrent()
        assertFalse(feature.state.value.pushEnabled)
        assertTrue(feature.state.value.settingsLoaded)
        assertTrue(repository.settingsWrites.isEmpty())
        assertEquals(0, platform.permissionRequests)
        feature.onCheckInCreated()
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
        assertTrue(feature.state.value.items.isNotEmpty())
    }

    @Test fun mountingAnInlineNotificationPreferenceRefreshesWithoutChangingItOrReadingInboxItems() = runTest {
        val account = Account()
        val repository = Repository().apply { enabled = false }
        val platform = Platform()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        val unreadBefore = feature.state.value.unreadCount
        val itemsBefore = feature.state.value.items
        feature.refresh()
        runCurrent()
        assertFalse(feature.state.value.pushEnabled)
        assertTrue(repository.settingsWrites.isEmpty())
        assertEquals(0, platform.permissionRequests)
        assertEquals(0, platform.explicitPermissionRequests)
        assertEquals(unreadBefore, feature.state.value.unreadCount)
        assertEquals(itemsBefore, feature.state.value.items)
    }

    @Test fun explicitToggleRequestsPermissionAndDenialDoesNotPretendPermissionWasGranted() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.setPushEnabled(true); feature.setPushEnabled(true); runCurrent()
        assertEquals(listOf(true), repository.settingsWrites)
        assertEquals(1, platform.explicitPermissionRequests)
        assertFalse(feature.state.value.permissionGranted)
        assertTrue(repository.registrations.isEmpty())
        platform.mutable.update { it.copy(permissionGranted = true, token = "token") }; runCurrent()
        assertTrue(feature.state.value.permissionGranted)
        assertEquals(listOf("token"), repository.registrations)
        feature.setPushEnabled(false); runCurrent()
        assertFalse(feature.state.value.pushEnabled)
        assertFalse(repository.enabled)
    }

    @Test fun settingsFailureCanBeRetriedAndFailedSaveKeepsPreviousValue() = runTest {
        val account = Account(); val repository = Repository().apply { failSettings = true }; val platform = Platform()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        assertFalse(feature.state.value.settingsLoaded)
        assertEquals(NotificationSettingsError.LoadFailed, feature.state.value.settingsError)
        repository.failSettings = false
        feature.refresh(); runCurrent()
        assertTrue(feature.state.value.settingsLoaded)
        repository.failSave = true
        feature.setPushEnabled(false); runCurrent()
        assertTrue(feature.state.value.pushEnabled)
        assertEquals(NotificationSettingsError.SaveFailed, feature.state.value.settingsError)
        assertFalse(feature.state.value.savingSettings)
    }

    @Test fun paginationDeduplicatesAndUnknownTypesRemainVisible() = runTest {
        val account = Account(); val repository = Repository()
        repository.page = { before ->
            if (before == null) NotificationPage(listOf(entry("first")), "first", 2)
            else NotificationPage(listOf(entry("first"), entry("second", "FutureType")), null, 2)
        }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.loadMore(); runCurrent()
        assertEquals(listOf("first", "second"), feature.state.value.items.map { it.id })
        assertEquals(NotificationKind.General, feature.state.value.items.last().kind)
        assertNull(feature.state.value.nextCursor)
    }

    @Test fun accountSwitchDiscardsLateInboxResponseIncludingReturnToSameAccount() = runTest {
        val account = Account(); val repository = Repository(); val late = CompletableDeferred<NotificationPage>()
        repository.page = { withContext(NonCancellable) { late.await() } }
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        account.user.value = "bob"; runCurrent()
        account.user.value = "alice"; runCurrent()
        val generation = feature.state.value.generation
        repository.page = { NotificationPage(listOf(entry("current")), null, 1) }
        late.complete(NotificationPage(listOf(entry("old")), null, 1)); runCurrent()
        feature.refresh(); runCurrent()
        assertEquals(generation, feature.state.value.generation)
        assertEquals(listOf("current"), feature.state.value.items.map { it.id })
    }

    @Test fun markAllUsesTheDisplayedSnapshotWithoutCollapsingLoadedPages() = runTest {
        val account = Account(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, Platform(), backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        val callsBefore = repository.inboxCalls
        feature.markAllRead(); runCurrent()
        assertEquals(listOf("first"), repository.readThrough)
        // The flags are applied locally; the loaded pages stay in place instead of a full reload.
        assertEquals(callsBefore, repository.inboxCalls)
        assertEquals(0, feature.state.value.unreadCount)
        assertEquals(1, feature.state.value.items.size)
        assertTrue(feature.state.value.items.single().read)
    }

    @Test fun permissionRevocationRemovesDeviceAndActivityIsThrottled() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        feature.foreground(); feature.foreground(); runCurrent()
        assertEquals(1, repository.activities)
        feature.onCheckInCreated()
        assertEquals(0, platform.permissionRequests)
        platform.mutable.update { it.copy(permissionGranted = false) }; runCurrent()
        assertTrue(repository.removals > 0)
        feature.onCheckInCreated()
        assertEquals(1, platform.permissionRequests)
    }

    @Test fun inboxPermissionOpportunityIsExplicitAndBackgroundRefreshesDoNotRepeatIt() = runTest {
        val account = Account()
        val platform = Platform()
        val repository = Repository()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        feature.onInboxOpened()
        repeat(3) {
            feature.refresh()
            feature.foreground()
            runCurrent()
        }
        assertEquals(1, platform.permissionRequests)
        assertEquals(0, platform.explicitPermissionRequests)
        assertTrue(repository.settingsWrites.isEmpty())
    }

    @Test fun aGuestCannotOfferInboxPermission() = runTest {
        val platform = Platform()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(Repository(), Account(), platform, backgroundScope, NotificationCity { emptyFlow() })
        runCurrent()
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
    }

    @Test fun anAlreadyAuthorizedUserIsNotPromptedWhenOpeningTheInbox() = runTest {
        val account = Account()
        val platform = Platform()
        val feature = NotificationPresenter(Repository(), account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
    }

    @Test fun anInboxOpenDoesNotGuessAnUnloadedNotificationPreference() = runTest {
        val account = Account()
        val repository = Repository().apply { failSettings = true }
        val platform = Platform()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
        repository.failSettings = false
        feature.refresh()
        runCurrent()
        assertEquals(0, platform.permissionRequests)
        feature.onInboxOpened()
        assertEquals(1, platform.permissionRequests)
    }

    @Test fun anUnavailablePushPlatformDoesNotOfferInboxPermission() = runTest {
        val account = Account()
        val platform = Platform()
        platform.mutable.update { it.copy(available = false, permissionGranted = false) }
        val feature = NotificationPresenter(Repository(), account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
    }

    @Test fun aStaleAccountCannotOfferInboxPermissionBeforeItsStateCollectorCatchesUp() = runTest {
        val account = Account()
        val platform = Platform()
        platform.mutable.update { it.copy(permissionGranted = false) }
        val feature = NotificationPresenter(Repository(), account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"
        runCurrent()
        account.user.value = "bob"
        feature.onInboxOpened()
        assertEquals(0, platform.permissionRequests)
    }

    @Test fun foregroundPushUpdatesInboxWithoutClosingThePanel() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        repository.page = { NotificationPage(listOf(entry("arrived")), null, 1) }
        platform.mutable.update { it.copy(notificationRevision = it.notificationRevision + 1) }; runCurrent()
        assertEquals("arrived", feature.state.value.items.single().id)
    }

    @Test fun pushArrivingDuringAnInboxLoadQueuesAnotherRefresh() = runTest {
        val account = Account(); val platform = Platform(); val repository = Repository()
        val feature = NotificationPresenter(repository, account, platform, backgroundScope, NotificationCity { emptyFlow() })
        account.user.value = "alice"; runCurrent()
        val loading = CompletableDeferred<NotificationPage>()
        repository.page = { loading.await() }
        feature.refresh(); runCurrent()
        platform.mutable.update { it.copy(notificationRevision = 1) }; runCurrent()
        repository.page = { NotificationPage(listOf(entry("newest")), null, 1) }
        loading.complete(NotificationPage(listOf(entry("older")), null, 1)); runCurrent()
        assertEquals("newest", feature.state.value.items.single().id)
    }
}

private fun entry(id: String, type: String = "ShopApproved") =
    Notification(id, type, "Кофейня добавлена", "Спасибо за ваш вклад", "2026-10-21T08:00:00Z", null, "Approved")

private class Account : NotificationAccount {
    val user = MutableStateFlow<String?>(null)
    var generation = 0L
    override val sessionGeneration get() = generation
    override val userId get() = user.value
    override fun observeUserId() = user
}

private class Platform : PushDevicePlatform {
    var permissionRequests = 0
    var explicitPermissionRequests = 0
    val mutable = MutableStateFlow(PushDeviceState("installation", true, true))
    override val state = mutable.asStateFlow()
    override fun setAccount(userId: String?) { mutable.update { it.copy(userId = userId, token = null) } }
    override fun requestPermission() { permissionRequests++ }
    override fun requestPermissionFromSettings() { explicitPermissionRequests++ }
}

private class Repository : NotificationRepository {
    var readNewsletter: () -> NewsletterPreference =
        { NewsletterPreference(NewsletterPreference.Status.PendingConfirmation, "r1") }
    var writeNewsletter: (Boolean, String) -> NewsletterPreference = { enabled, _ ->
        NewsletterPreference(if (enabled) NewsletterPreference.Status.Subscribed else NewsletterPreference.Status.Unsubscribed, "r2")
    }
    var checkNewsletterLease: suspend (() -> Boolean) -> Unit = {}
    override suspend fun newsletterPreference(allowed: () -> Boolean) = readNewsletter()
    override suspend fun setNewsletterEnabled(enabled: Boolean, revision: String, allowed: () -> Boolean): NewsletterPreference {
        checkNewsletterLease(allowed)
        return writeNewsletter(enabled, revision)
    }

    var target: suspend (String) -> NotificationTarget? = { null }
    override suspend fun destination(notificationId: String) = target(notificationId)
    var enabled = true
    var failSettings = false
    var failSave = false
    val settingsWrites = mutableListOf<Boolean>()
    val registrations = mutableListOf<String>()
    val readThrough = mutableListOf<String>()
    var removals = 0
    var activities = 0
    var page: suspend (String?) -> NotificationPage = { NotificationPage(listOf(entry("first")), null, 1) }
    override suspend fun inbox(before: String?): NotificationPage { inboxCalls++; return page(before) }
    override suspend fun pushEnabled(): Boolean { if (failSettings) error("offline"); return enabled }
    override suspend fun setPushEnabled(enabled: Boolean) { if (failSave) error("offline"); settingsWrites += enabled; this.enabled = enabled }
    override suspend fun setCity(citySlug: String?) = Unit
    var inboxCalls = 0
    var markReadHandler: suspend (String) -> Unit = {}
    var markAllReadHandler: suspend (String) -> Unit = {}
    override suspend fun markRead(id: String) = markReadHandler(id)
    override suspend fun markAllRead(throughId: String) { readThrough += throughId; markAllReadHandler(throughId) }
    override suspend fun register(installationId: String, token: String) { registrations += token }
    override suspend fun remove(installationId: String) { removals++ }
    override suspend fun activity() { activities++ }
}
