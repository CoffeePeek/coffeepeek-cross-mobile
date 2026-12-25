package com.coffeepeek.admin.di.homecheckin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import com.coffeepeek.admin.analytics.*
import com.coffeepeek.admin.di.shop.CheckInTestSessions
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionStore
import com.coffeepeek.feature.homecheckin.api.HomeCheckInBean
import com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import kotlin.test.*

/** App-only navigation/account/analytics policy; no backend, production Application or form writes. */
@OptIn(ExperimentalCoroutinesApi::class)
class GlobalCheckInFlowTest {
    private val dispatcher = StandardTestDispatcher()
    private val stores = mutableListOf<ViewModelStore>()
    private val services = mutableListOf<AnalyticsService>()
    @BeforeTest fun setup() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun cleanup() {
        stores.forEach { it.clear() }
        // runTest has already cancelled each fake service actor; do not await a new command here.
        services.forEach { it.setForeground(false) }
        Dispatchers.resetMain()
    }

    private class Entry : HomeCheckInEditorEntry {
        @Composable override fun Content(preparationId: String?, sessionGeneration: Int, accessAllowed: Boolean,
            onClose: () -> Unit, onSaved: (String, Boolean) -> Unit, onDismissAllowedChange: (Boolean) -> Unit,
            modifier: Modifier, bean: HomeCheckInBean?) = error("Unit navigation tests must not render a form")
    }
    private class Fixture(val model: GlobalCheckInFlow, val store: ViewModelStore,
        val sdk: RecordingTransport, val service: AnalyticsService, val handoffs: MutableList<CheckInTracker?>,
        val intent: CheckInTracker?)

    private suspend fun TestScope.fixture(sessions: SessionStore = CheckInTestSessions(), accepted: Boolean = false,
        homeBean: HomeCheckInBean? = null, picker: Boolean = false): Fixture {
        val sdk = RecordingTransport()
        val service = analytics(MemoryConsent(if (accepted) AnalyticsConsent.Accepted else AnalyticsConsent.Declined), sdk)
            .also(services::add)
        service.setForeground(true); service.restoreConsent(); service.syncIdentity("fixture-owner")
        Analytics.install(service)
        val handoffs = mutableListOf<CheckInTracker?>()
        val intent = if (picker) CheckInTracker(CheckInKind.Visit, CheckInSource.Global) else null
        val model = GlobalCheckInFlow(sessions, homeBean = homeBean, intent = intent) { lease, tracker ->
            assertTrue(lease.isCurrent() && lease.isLoggedIn)
            handoffs += tracker
            Entry()
        }
        val store = ViewModelStore().also(stores::add)
        store.put("global-create", model)
        return Fixture(model, store, sdk, service, handoffs, intent)
    }
    private fun GlobalCheckInFlow.homeDestination() = assertIs<GlobalCheckInDestination.Home>(state.value)
    private fun GlobalCheckInFlow.closed() = assertIs<GlobalCheckInDestination.Closed>(state.value)

    @Test fun theFormOpensStraightAwayAndContinuesTheIntentOfTheShopPicker() = runTest(dispatcher) {
        val f = fixture(accepted = true, picker = true)
        f.model.homeDestination()
        assertSame(f.intent, f.handoffs.single())
        f.model.cancel(f.model.homeDestination()); runCurrent()
        assertEquals(GlobalCheckInOutcome.Close, f.model.claim(f.model.closed()))
        assertEquals(1, f.sdk.events.count { it.first == "check_in_flow_started" })
        assertEquals("home", f.sdk.events.single { it.first == "check_in_kind_selected" }.second["kind"])
        assertEquals(1, f.sdk.events.count { it.first == "check_in_cancelled" })
    }

    @Test fun aShelfBrewStartsItsOwnHomeFlowWithoutAKindChoice() = runTest(dispatcher) {
        val f = fixture(accepted = true, homeBean = HomeCheckInBean("kenya", "Кения"))
        val home = f.model.homeDestination()
        assertEquals(HomeCheckInBean("kenya", "Кения"), f.model.homeBean)
        f.model.cancel(home); f.model.cancel(home); f.store.clear(); runCurrent()
        assertEquals("home", f.sdk.events.single { it.first == "check_in_flow_started" }.second["kind"])
        assertEquals(0, f.sdk.events.count { it.first == "check_in_kind_selected" })
        assertEquals(1, f.sdk.events.count { it.first == "check_in_cancelled" })
    }

    @Test fun homeAndParentShareOneTrackerWithoutDuplicatingStartAttemptOrCreated() = runTest(dispatcher) {
        val f = fixture(accepted = true)
        val tracker = assertNotNull(f.handoffs.single())
        val adapter = AppHomeCheckInAnalytics(f.model::canAccess, false, CheckInSource.Global, tracker)
        adapter.record(com.coffeepeek.feature.homecheckin.impl.ui.data.HomeCheckInEditorMetric.Opened)
        tracker.submit(); tracker.saved("Private", false)
        f.model.saved(f.model.homeDestination(), "created")
        assertEquals(GlobalCheckInOutcome.Saved, f.model.claim(f.model.closed()))
        f.store.clear(); runCurrent()
        assertEquals(0, f.sdk.events.count { it.first == "check_in_start_attempted" }) // Caller owns the button attempt.
        assertEquals(1, f.sdk.events.count { it.first == "check_in_flow_started" })
        assertEquals(1, f.sdk.events.count { it.first == "check_in_saved" })
        assertEquals(1, f.sdk.events.count { it.first == "check_in_created" })
        assertEquals(0, f.sdk.events.count { it.first == "check_in_cancelled" })
        assertEquals(1, f.sdk.events.mapNotNull { it.second["flow_id"] }.toSet().size)
    }

    @Test fun busyFormCannotBeDismissedButItsConfirmedSaveIsTerminalExactlyOnce() = runTest(dispatcher) {
        val f = fixture()
        val home = f.model.homeDestination()
        f.model.setDismissAllowed(home, false)
        f.model.cancel(home)
        assertSame(home, f.model.state.value)
        f.model.saved(home, "saved"); f.model.saved(home, "saved")
        val closed = f.model.closed()
        assertEquals(GlobalCheckInOutcome.Saved, f.model.claim(closed))
        assertNull(f.model.claim(closed))
        assertEquals(1, f.handoffs.size)
    }

    @Test fun blankSaveIdCannotReportSuccess() = runTest(dispatcher) {
        val f = fixture()
        val home = f.model.homeDestination()
        f.model.saved(home, " ")
        assertSame(home, f.model.state.value)
    }

    @Test fun unlockedFormCancelAndLaterDisposalEmitOnlyOneCancellation() = runTest(dispatcher) {
        val f = fixture(accepted = true)
        val home = f.model.homeDestination()
        val tracker = assertNotNull(f.handoffs.single())
        f.model.cancel(home)
        tracker.cancel("close") // The form's own disposal can report the same terminal outcome.
        f.store.clear(); runCurrent()
        assertEquals(GlobalCheckInOutcome.Close, f.model.claim(f.model.closed()))
        assertEquals(1, f.sdk.events.count { it.first == "check_in_cancelled" })
    }

    @Test fun guestAndExpiredCredentialsNeverOpenEditorOrStartAnalytics() = runTest(dispatcher) {
        for (session in listOf(null, Session("", userId = "owner"))) {
            val f = fixture(CheckInTestSessions(session), accepted = true)
            runCurrent()
            assertTrue(f.handoffs.isEmpty())
            assertEquals(GlobalCheckInOutcome.Close, f.model.claim(f.model.closed()))
            assertTrue(f.sdk.events.isEmpty())
        }
    }

    @Test fun tokenRenewalKeepsTheSameFormAndAllowsItsOutcome() = runTest(dispatcher) {
        val sessions = CheckInTestSessions()
        val f = fixture(sessions)
        val home = f.model.homeDestination()
        sessions.applySession(Session("renewed", userId = "owner")); runCurrent()
        assertSame(home, f.model.state.value)
        f.model.saved(home, "saved")
        assertEquals(GlobalCheckInOutcome.Saved, f.model.claim(f.model.closed()))
    }

    @Test fun accountReplacementRejectsLateSaveAndUnlock() = runTest(dispatcher) {
        val sessions = CheckInTestSessions()
        val f = fixture(sessions)
        val previous = f.model.homeDestination()
        sessions.applySession(Session("other", userId = "other")); runCurrent()
        f.model.saved(previous, "private-id"); f.model.setDismissAllowed(previous, true)
        f.model.cancel(previous)
        assertEquals(GlobalCheckInOutcome.Close, f.model.claim(f.model.closed()))
        assertEquals(1, f.handoffs.size)
        assertFalse(f.model.lease.isCurrent())
    }

    @Test fun replacementBeforeOutcomeDeliveryDoesNotRefreshOrNavigateForAnotherAccount() = runTest(dispatcher) {
        val sessions = CheckInTestSessions()
        val f = fixture(sessions)
        f.model.saved(f.model.homeDestination(), "saved")
        val oldCompletion = f.model.closed()
        sessions.applySession(null) // No collector tick needed for the independent lease guard.
        assertEquals(GlobalCheckInOutcome.Close, f.model.claim(oldCompletion))
        runCurrent()
        assertNull(f.model.claim(f.model.closed()))
    }

    @Test fun sessionObserverFailureClosesAndPermanentlyRevokesThePrivateFlow() = runTest(dispatcher) {
        val sessions = object : SessionStore by CheckInTestSessions() {
            override fun observeSession() = flow<Session?> { throw IllegalStateException("Private transport details") }
        }
        val f = fixture(sessions)
        runCurrent()
        assertFalse(f.model.canAccess())
        assertTrue(f.handoffs.isEmpty())
        assertEquals(GlobalCheckInOutcome.Close, f.model.claim(f.model.closed()))
    }

    @Test fun disposingAnOpenFormRevokesItsLeaseAndCancelsTheOneFlow() = runTest(dispatcher) {
        val f = fixture(accepted = true)
        val previous = f.model.homeDestination()
        f.store.clear()
        f.model.saved(previous, "late"); runCurrent()
        assertFalse(f.model.canAccess())
        assertEquals(1, f.handoffs.size)
        assertSame(previous, f.model.state.value)
        assertEquals(1, f.sdk.events.count { it.first == "check_in_cancelled" })
    }

    @Test fun consentDeclinedAtOpeningDoesNotReplayAfterAcceptance() = runTest(dispatcher) {
        val f = fixture()
        f.service.setConsent(AnalyticsConsent.Accepted)
        assertNotNull(f.handoffs.single()).saved("Private", false)
        f.model.saved(f.model.homeDestination(), "saved"); runCurrent()
        assertTrue(f.sdk.events.isEmpty())
    }
}
