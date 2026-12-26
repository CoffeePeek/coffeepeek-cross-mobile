package com.coffeepeek.admin.di.homecheckin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.checkinhistory.HistoryCreationAnalytics
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.api.HomeCheckInBean
import com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * App navigation/lease only; the feature owns form state, validation, photos and writes. With [homeBean] the flow skips the
 * menu and opens the Home form with that coffee already chosen ("Заварить чашку" from a shelf bag).
 */
internal class GlobalCheckInFlow(
    sessions: SessionReader,
    private val onCreated: () -> Unit = {},
    val homeBean: HomeCheckInBean? = null,
    source: CheckInSource = CheckInSource.Global,
    private val loadShops: suspend (CheckInHistorySession) -> Result<CheckInCreateShops> = { Result.success(CheckInCreateShops()) },
    private val createEditor: (CheckInHistorySession, CheckInTracker?) -> HomeCheckInEditorEntry,
) : ViewModel() {
    val lease = CheckInHistorySession(sessions)
    private val analytics = HistoryCreationAnalytics(trackAttempt = false, source) { canAccess() }
    private val mutableState = MutableStateFlow<GlobalCheckInDestination>(GlobalCheckInDestination.Picker)
    val state = mutableState.asStateFlow()
    private val mutableShops = MutableStateFlow(CheckInCreateShops())
    /** Coffee shops of the menu; they appear in the open menu once they are known. */
    val shops = mutableShops.asStateFlow()
    private var shopsJob: Job? = null
    private var tracker: CheckInTracker? = null
    private var delivered = false

    init {
        if (canAccess()) analytics.opened() else revoke()
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            sessions.observeSession().catch { error ->
                if (error is CancellationException) throw error
                revoke()
            }.collect { if (!lease.isCurrent(it)) revoke() }
        }
        if (homeBean != null) home() else if (canAccess()) suggestShops()
    }

    private fun suggestShops() {
        shopsJob = viewModelScope.launch {
            loadShops(lease).onSuccess { if (canAccess() && mutableState.value === GlobalCheckInDestination.Picker) mutableShops.value = it }
        }
    }

    private fun leaveMenu(destination: GlobalCheckInDestination) {
        shopsJob?.cancel()
        mutableState.value = destination
    }

    fun canAccess() = lease.isLoggedIn && lease.isCurrent()

    fun home() {
        if (!canAccess() || mutableState.value !== GlobalCheckInDestination.Picker) return
        tracker = analytics.home()
        leaveMenu(GlobalCheckInDestination.Home(createEditor(lease, tracker)))
    }

    /** The check-in form of [slug], or the full choice of a coffee shop without one. */
    fun shop(slug: String? = null) {
        if (!canAccess() || mutableState.value !== GlobalCheckInDestination.Picker) return
        tracker = analytics.shop()
        leaveMenu(GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Shop, slug))
    }

    /** Adding a bag is not a check-in: the menu closes and the application opens the scan. */
    fun shelfBag() {
        if (!canAccess() || mutableState.value !== GlobalCheckInDestination.Picker) return
        analytics.cancelled("shelf_bag")
        leaveMenu(GlobalCheckInDestination.Closed(GlobalCheckInOutcome.ShelfBag))
    }

    fun cancel(expected: GlobalCheckInDestination) {
        if (!owns(expected) || expected is GlobalCheckInDestination.Closed ||
            expected is GlobalCheckInDestination.Home && !expected.dismissAllowed.value) return
        cancelTracker()
        leaveMenu(GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Close))
    }

    fun setDismissAllowed(expected: GlobalCheckInDestination.Home, allowed: Boolean) {
        if (owns(expected)) expected.setDismissAllowed(allowed)
    }

    fun saved(expected: GlobalCheckInDestination.Home, id: String) {
        if (!owns(expected) || id.isBlank()) return
        // Accepted save is terminal even while the outer sheet still reports busy.
        tracker = null
        mutableState.value = GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Saved)
        onCreated()
    }

    /** Terminal callback is consumed once while STARTED, with the latest caller and lease. */
    fun claim(expected: GlobalCheckInDestination.Closed): GlobalCheckInCompletion? {
        if (delivered || mutableState.value !== expected) return null
        delivered = true
        val outcome = if (canAccess()) expected.outcome else GlobalCheckInOutcome.Close
        val toShop = outcome == GlobalCheckInOutcome.Shop
        return GlobalCheckInCompletion(outcome, tracker.takeIf { toShop }, expected.shopSlug.takeIf { toShop })
            .also { tracker = null }
    }

    private fun owns(expected: GlobalCheckInDestination) = canAccess() && mutableState.value === expected

    private fun cancelTracker() {
        if (canAccess()) {
            analytics.cancelled()
            tracker?.cancel("close")
        }
        tracker = null
    }

    private fun revoke() {
        lease.revoke()
        tracker = null
        leaveMenu(GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Close))
    }

    override fun onCleared() {
        if (!delivered) cancelTracker()
        lease.revoke()
    }
}

internal sealed interface GlobalCheckInDestination {
    data object Picker : GlobalCheckInDestination
    class Home(val entry: HomeCheckInEditorEntry) : GlobalCheckInDestination {
        private val mutableDismissAllowed = MutableStateFlow(true)
        val dismissAllowed = mutableDismissAllowed.asStateFlow()
        fun setDismissAllowed(allowed: Boolean) { mutableDismissAllowed.value = allowed }
    }
    class Closed(val outcome: GlobalCheckInOutcome, val shopSlug: String? = null) : GlobalCheckInDestination
}

internal enum class GlobalCheckInOutcome { Close, Saved, Shop, ShelfBag }
internal class GlobalCheckInCompletion(val outcome: GlobalCheckInOutcome, val shopTracker: CheckInTracker?, val shopSlug: String? = null)
