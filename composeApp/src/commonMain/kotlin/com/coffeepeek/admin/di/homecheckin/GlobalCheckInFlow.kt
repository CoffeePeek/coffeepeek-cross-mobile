package com.coffeepeek.admin.di.homecheckin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.coffeepeek.admin.analytics.CheckInKind
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.homecheckin.api.HomeCheckInBean
import com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * App navigation/lease only; the feature owns form state, validation, photos and writes. The Home form opens straight away:
 * from the shop picker with its [intent], or with [homeBean] already chosen ("Заварить чашку" from a shelf bag).
 */
internal class GlobalCheckInFlow(
    sessions: SessionReader,
    private val onCreated: () -> Unit = {},
    val homeBean: HomeCheckInBean? = null,
    private val intent: CheckInTracker? = null,
    private val createEditor: (CheckInHistorySession, CheckInTracker?) -> HomeCheckInEditorEntry,
) : ViewModel() {
    val lease = CheckInHistorySession(sessions)
    private val mutableState = MutableStateFlow<GlobalCheckInDestination>(GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Close))
    val state = mutableState.asStateFlow()
    private var tracker: CheckInTracker? = null
    private var delivered = false

    init {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            sessions.observeSession().catch { error ->
                if (error is CancellationException) throw error
                revoke()
            }.collect { if (!lease.isCurrent(it)) revoke() }
        }
        if (canAccess()) open() else revoke()
    }

    fun canAccess() = lease.isLoggedIn && lease.isCurrent()

    private fun open() {
        tracker = intent?.also { it.kind(CheckInKind.Home) } ?: CheckInTracker(CheckInKind.Home, CheckInSource.Global)
        mutableState.value = GlobalCheckInDestination.Home(createEditor(lease, tracker))
    }

    fun cancel(expected: GlobalCheckInDestination) {
        if (!owns(expected) || expected is GlobalCheckInDestination.Closed ||
            expected is GlobalCheckInDestination.Home && !expected.dismissAllowed.value) return
        cancelTracker()
        mutableState.value = GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Close)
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
    fun claim(expected: GlobalCheckInDestination.Closed): GlobalCheckInOutcome? {
        if (delivered || mutableState.value !== expected) return null
        delivered = true
        val outcome = if (canAccess()) expected.outcome else GlobalCheckInOutcome.Close
        tracker = null
        return outcome
    }

    private fun owns(expected: GlobalCheckInDestination) = canAccess() && mutableState.value === expected

    private fun cancelTracker() {
        if (canAccess()) tracker?.cancel("close")
        tracker = null
    }

    private fun revoke() {
        lease.revoke()
        tracker = null
        mutableState.value = GlobalCheckInDestination.Closed(GlobalCheckInOutcome.Close)
    }

    override fun onCleared() {
        if (!delivered) cancelTracker()
        lease.revoke()
    }
}

internal sealed interface GlobalCheckInDestination {
    class Home(val entry: HomeCheckInEditorEntry) : GlobalCheckInDestination {
        private val mutableDismissAllowed = MutableStateFlow(true)
        val dismissAllowed = mutableDismissAllowed.asStateFlow()
        fun setDismissAllowed(allowed: Boolean) { mutableDismissAllowed.value = allowed }
    }
    class Closed(val outcome: GlobalCheckInOutcome) : GlobalCheckInDestination
}

internal enum class GlobalCheckInOutcome { Close, Saved }
