package com.coffeepeek.feature.notifications.impl

import com.coffeepeek.feature.notifications.api.*
import com.coffeepeek.feature.notifications.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/** The notification feature of the application: [repository], [account] and [platform] are supplied by the composition root. */
fun createNotificationFeature(repository: NotificationRepository, account: NotificationAccount,
    platform: PushDevicePlatform, city: NotificationCity): NotificationFeature =
    NotificationPresenter(repository, account, platform, city = city)

internal class NotificationPresenter(
    private val repository: NotificationRepository,
    private val account: NotificationAccount,
    private val platform: PushDevicePlatform,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val city: NotificationCity,
) : NotificationFeature {
    private val lock = Mutex()
    private val mutable = MutableStateFlow(NotificationInboxState())
    override val state = mutable.asStateFlow()
    private var activityAt: TimeSource.Monotonic.ValueTimeMark? = null
    private var loggingOut = false
    private var loadJob: Job? = null
    private var settingsJob: Job? = null
    private var newsletterJob: Job? = null
    private var readJob: Job? = null
    private var cityJob: Job? = null
    private var streakJob: Job? = null
    private val cityRefresh = MutableStateFlow(0L)
    private val cityLock = Mutex()
    private val pendingReadIds = MutableStateFlow<Set<String>>(emptySet())
    private var refreshPending = false
    private fun account() = account.userId
    private fun current(snapshot: NotificationInboxState) = !loggingOut && account() == snapshot.accountId &&
        state.value.generation == snapshot.generation

    init {
        scope.launch {
            account.observeIdentity().distinctUntilChanged().collect { (user, _) -> accountChanged(user) }
        }
        scope.launch {
            var receivedRevision = platform.state.value.notificationRevision
            platform.state.collectLatest { device ->
                mutable.update { it.copy(deviceAvailable = device.available, permissionGranted = device.permissionGranted) }
                if (receivedRevision != device.notificationRevision) {
                    receivedRevision = device.notificationRevision
                    refresh()
                }
                syncDevice()
                if (device.streak?.timeZone != null) refreshStreak()
            }
        }
    }

    private fun accountChanged(user: String?) {
        loadJob?.cancel()
        settingsJob?.cancel()
        newsletterJob?.cancel()
        readJob?.cancel()
        cityJob?.cancel()
        streakJob?.cancel()
        pendingReadIds.value = emptySet()
        refreshPending = false
        loggingOut = false
        activityAt = null
        mutable.value = NotificationInboxState(accountId = user, generation = state.value.generation + 1)
        platform.setAccount(user)
        observeCity(state.value)
        if (user != null) foreground()
    }

    private fun observeCity(snapshot: NotificationInboxState) {
        if (snapshot.accountId == null) return
        cityJob = scope.launch {
            combine(city.observeSelectedCity(), cityRefresh) { selection, _ -> selection }
                .conflate()
                .collect { selection -> syncCity(snapshot, selection) }
        }
    }

    private suspend fun syncCity(snapshot: NotificationInboxState, selection: NotificationCitySelection) = cityLock.withLock {
        if (!current(snapshot)) return@withLock
        try {
            repository.setCity(selection.citySlug)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // No success is cached: retry on foreground entry or the next selected city.
        }
    }

    private suspend fun syncDevice(refreshSettings: Boolean = false) = lock.withLock {
        val snapshot = state.value
        val user = snapshot.accountId ?: return@withLock
        if (!current(snapshot)) return@withLock
        if (!snapshot.settingsLoaded || refreshSettings) {
            try {
                val enabled = repository.pushEnabled()
                if (!current(snapshot)) return@withLock
                mutable.update { it.copy(pushEnabled = enabled, settingsLoaded = true, settingsError = null) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (current(snapshot)) mutable.update { it.copy(settingsError = NotificationSettingsError.LoadFailed) }
                return@withLock
            }
        }
        val device = platform.state.value
        if (!current(snapshot) || device.userId != user || device.installationId.isBlank() || !device.available) return@withLock
        try {
            val token = device.token
            if (state.value.pushEnabled && device.permissionGranted && !token.isNullOrBlank())
                registerDevice(snapshot, device, token)
            else if (!state.value.pushEnabled || !device.permissionGranted) removeDevice(device, user)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Retry device synchronization on foreground entry or a token update. */ }
    }

    private suspend fun removeDevice(device: PushDeviceState, user: String) {
        platform.streakDisabled(user)
        repository.remove(device.installationId)
    }

    private suspend fun registerDevice(snapshot: NotificationInboxState, device: PushDeviceState, token: String) {
        val streak = device.streak
        if (streak == null) repository.register(device.installationId, token)
        else repository.registerStreak(device.installationId, token,
            StreakRegistration(streak.platform, streak.timeZone, streak.language,
                streak.pushToStartToken, streak.activityToken, streak.activityDate)) { current(snapshot) }
    }

    private fun refreshStreak() {
        val snapshot = state.value
        val zone = platform.state.value.streak?.timeZone ?: return
        if (snapshot.accountId == null || !current(snapshot)) return
        streakJob?.cancel()
        streakJob = scope.launch {
            try {
                val streak = repository.streak(zone) { current(snapshot) } ?: return@launch
                if (current(snapshot)) publishStreak(snapshot, streak)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Retry on foreground and successful check-ins. */ }
        }
    }

    private fun publishStreak(snapshot: NotificationInboxState, streak: StreakSnapshot) {
        mutable.update {
            if (it.accountId != snapshot.accountId || it.generation != snapshot.generation) it
            else it.copy(streak = CheckInStreak(streak.days, streak.checkedInToday, streak.localDate, streak.deadlineUnixSeconds))
        }
        if (current(snapshot) && streak.checkedInToday) snapshot.accountId?.let(platform::streakCompleted)
    }

    override fun foreground() {
        cityRefresh.update { it + 1 }
        refreshStreak()
        scope.launch {
            syncDevice(refreshSettings = true)
            val snapshot = state.value
            if (snapshot.accountId == null || !current(snapshot) || (activityAt?.elapsedNow()?.inWholeSeconds ?: 60) < 60) return@launch
            try {
                repository.activity()
                if (current(snapshot)) activityAt = TimeSource.Monotonic.markNow()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { }
        }
        refresh()
    }

    override fun refresh() = load(more = false)
    override fun loadMore() = load(more = true)

    private fun load(more: Boolean, keepError: Boolean = false) {
        val snapshot = state.value
        if (snapshot.accountId == null || !current(snapshot)) return
        if (loadJob?.isActive == true || snapshot.markingRead) {
            if (!more) refreshPending = true
            return
        }
        val cursor = if (more) snapshot.nextCursor ?: return else null
        if (!more) refreshPending = false
        mutable.update { it.copy(loading = !more, loadingMore = more, error = if (keepError) it.error else null) }
        loadJob = scope.launch {
            try {
                val page = repository.inbox(cursor)
                if (!current(snapshot)) return@launch
                val items = page.items.map { notification ->
                    NotificationItem(notification.id,
                        NotificationKind.entries.firstOrNull { it.name == notification.type } ?: NotificationKind.General,
                        notification.title, notification.body, notification.createdAtUtc, notification.readAtUtc != null,
                        notification.status, canOpen = notification.canOpen())
                }
                mutable.update { it.copy(items = if (more) (it.items + items).distinctBy(NotificationItem::id) else items,
                    unreadCount = page.unreadCount, nextCursor = page.nextCursor, loading = false, loadingMore = false) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (current(snapshot)) mutable.update { it.copy(loading = false, loadingMore = false, error = NotificationInboxError.LoadFailed) }
            } finally {
                if (current(snapshot)) {
                    loadJob = null
                    if (refreshPending) refresh()
                }
            }
        }
        if (!snapshot.settingsLoaded) scope.launch { syncDevice() }
    }

    override fun setPushEnabled(enabled: Boolean) {
        val snapshot = state.value
        if (snapshot.accountId == null || !current(snapshot) || !snapshot.settingsLoaded || snapshot.savingSettings || !snapshot.deviceAvailable) return
        mutable.update { it.copy(savingSettings = true, settingsError = null) }
        settingsJob = scope.launch {
            try {
                lock.withLock {
                    if (!current(snapshot)) return@withLock
                    repository.setPushEnabled(enabled)
                    if (current(snapshot)) mutable.update { it.copy(pushEnabled = enabled, savingSettings = false) }
                }
                if (!current(snapshot)) return@launch
                if (enabled && !platform.state.value.permissionGranted) platform.requestPermissionFromSettings()
                syncDevice()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (current(snapshot)) mutable.update { it.copy(savingSettings = false, settingsError = NotificationSettingsError.SaveFailed) }
            }
        }
    }

    override fun refreshNewsletterPreference() = changeNewsletter(null, null)

    override fun setNewsletterEnabled(enabled: Boolean, revision: String) = changeNewsletter(enabled, revision)

    private fun changeNewsletter(enabled: Boolean?, revision: String?) {
        val snapshot = state.value
        val sessionGeneration = account.sessionGeneration
        val allowed = { current(snapshot) && account.sessionGeneration == sessionGeneration }
        if (snapshot.accountId == null || !allowed() || snapshot.newsletterBusy) return
        if (enabled != null && (revision == null || snapshot.newsletterRevision != revision
                || snapshot.newsletterSessionGeneration != sessionGeneration)) return
        if (!mutable.compareAndSet(snapshot, snapshot.copy(newsletterBusy = true, newsletterError = null))) return
        newsletterJob = scope.launch {
            try {
                if (!allowed()) return@launch
                val result = if (enabled == null) repository.newsletterPreference(allowed)
                    else repository.setNewsletterEnabled(enabled, checkNotNull(revision), allowed)
                currentCoroutineContext().ensureActive()
                storeNewsletter(result, sessionGeneration, allowed)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (allowed()) reloadAfterNewsletterFailure(enabled != null, sessionGeneration, allowed)
            } finally {
                if (current(snapshot)) mutable.update { it.copy(newsletterBusy = false) }
            }
        }
    }

    private suspend fun reloadAfterNewsletterFailure(writeAttempt: Boolean, generation: Long, allowed: () -> Boolean) {
        mutable.update { if (!allowed()) it else it.copy(newsletterStatus = null, newsletterRevision = null,
            newsletterSessionGeneration = null,
            newsletterError = if (writeAttempt) NotificationSettingsError.SaveFailed else NotificationSettingsError.LoadFailed) }
        if (!writeAttempt || !allowed()) return
        try {
            val result = repository.newsletterPreference(allowed)
            currentCoroutineContext().ensureActive()
            storeNewsletter(result, generation, allowed)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            mutable.update { if (allowed()) it.copy(newsletterError = NotificationSettingsError.LoadFailed) else it }
        }
    }

    private fun storeNewsletter(preference: NewsletterPreference, generation: Long, allowed: () -> Boolean) {
        val status = when (preference.status) {
            NewsletterPreference.Status.PendingConfirmation -> NotificationNewsletterStatus.PendingConfirmation
            NewsletterPreference.Status.PendingEmailVerification -> NotificationNewsletterStatus.PendingEmailVerification
            NewsletterPreference.Status.Subscribed -> NotificationNewsletterStatus.Subscribed
            NewsletterPreference.Status.Unsubscribed -> NotificationNewsletterStatus.Unsubscribed
        }
        mutable.update { if (!allowed()) it else it.copy(newsletterStatus = status, newsletterRevision = preference.revision,
            newsletterSessionGeneration = generation) }
    }

    override fun markRead(id: String) = read(id)
    override fun markAllRead() = read(null)

    override suspend fun destination(notificationId: String): NotificationDestination? {
        val snapshot = state.value
        if (snapshot.accountId == null || !current(snapshot)) return null
        val target = repository.destination(notificationId)
        currentCoroutineContext().ensureActive()
        return target?.toDestination().takeIf { current(snapshot) }
    }

    private fun read(id: String?) {
        val snapshot = state.value
        if (snapshot.accountId == null || !current(snapshot)) return
        if (id != null && (id.isBlank() || id.any { it in "/\\?#" || it.isISOControl() })) return
        val item = if (id == null) snapshot.items.firstOrNull() else snapshot.items.firstOrNull { it.id == id }
        if (id != null && item?.read == true) return
        if (snapshot.markingRead) {
            if (id != null) pendingReadIds.update { it + id }
            return
        }
        if (id == null && (snapshot.loading || snapshot.loadingMore || snapshot.unreadCount == 0)) return
        if (id == null && item == null) return
        val targetId = id ?: item?.id ?: return
        if (targetId.isBlank() || targetId.any { it in "/\\?#" || it.isISOControl() }) return
        mutable.update { it.copy(markingRead = true, error = null) }
        readJob = scope.launch { writeRead(snapshot, id, targetId, item != null) }
    }

    private suspend fun writeRead(snapshot: NotificationInboxState, id: String?, targetId: String, wasLoaded: Boolean) {
        try {
            if (id == null) repository.markAllRead(targetId) else repository.markRead(id)
            if (!current(snapshot)) return
            applyRead(id, wasLoaded)
            drainPendingReads()
            // The unread flags and the count are updated locally; a full reload here would
            // collapse the loaded pages and jerk the list.
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (current(snapshot)) readFailed()
        }
    }

    private fun applyRead(id: String?, wasLoaded: Boolean) {
        mutable.update { value -> value.copy(markingRead = false,
            items = value.items.map { if (id == null || it.id == id) it.copy(read = true) else it },
            unreadCount = if (id == null) 0 else if (wasLoaded) (value.unreadCount - 1).coerceAtLeast(0) else value.unreadCount) }
    }

    private fun readFailed() {
        mutable.update { it.copy(markingRead = false, error = NotificationInboxError.MarkReadFailed) }
        drainPendingReads()
        // Serve any refresh queued during the write without hiding why the write failed.
        if (refreshPending) load(more = false, keepError = true)
    }

    private fun drainPendingReads() {
        while (!state.value.markingRead) {
            val id = pendingReadIds.value.firstOrNull() ?: return
            pendingReadIds.update { it - id }
            read(id)
        }
    }

    override fun onCheckInCreated() {
        val snapshot = state.value
        snapshot.accountId?.takeIf { current(snapshot) }?.let(platform::streakCompleted)
        refreshStreak()
        offerPermission()
    }

    override fun onInboxOpened() = offerPermission()

    private fun offerPermission() {
        val snapshot = state.value
        val device = platform.state.value
        if (snapshot.accountId != null && current(snapshot) && snapshot.settingsLoaded && snapshot.pushEnabled && device.available && !device.permissionGranted)
            platform.requestPermission()
    }

    override suspend fun beforeLogout() {
        loggingOut = true
        cityJob?.cancel()
        streakJob?.cancel()
        loadJob?.cancel()
        settingsJob?.cancel()
        newsletterJob?.cancel()
        readJob?.cancel()
        pendingReadIds.value = emptySet()
        mutable.value = NotificationInboxState(generation = state.value.generation + 1)
        try {
            withTimeoutOrNull(3_000) { lock.withLock { if (account() != null && platform.state.value.installationId.isNotBlank()) repository.remove(platform.state.value.installationId) } }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { }
        finally { platform.setAccount(null) }
    }
}
