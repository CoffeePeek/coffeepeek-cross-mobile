package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the check state exposes to the UI, characterized before the logic moves to a ViewModel. */
class AppUpdateCheckBehaviourTest {
    private val url = "https://example.com/app.apk"
    private val failure = UpdateCheckFeedback.CheckFailed
    private val upToDate = UpdateCheckFeedback.UpToDate

    private class Repo(var update: AppUpdate? = null, var dismissedStored: Long? = null) : AppUpdateRepository {
        var fetches = 0
        var dismissReads = 0
        var known: AppUpdate? = null
        var knownError: Throwable? = null
        var dismissWrites = 0
        var gate: CompletableDeferred<Unit>? = null
        var fetchError: Throwable? = null
        var dismissError: Throwable? = null
        override suspend fun fetch(): AppUpdate? { fetches++; gate?.await(); fetchError?.let { throw it }; return update }
        override suspend fun lastKnown(): AppUpdate? { knownError?.let { throw it }; return known }
        override suspend fun dismissedVersion(): Long? { dismissReads++; return dismissedStored }
        override suspend fun dismiss(version: Long) { dismissWrites++; dismissError?.let { throw it }; dismissedStored = version }
    }

    private suspend fun AppUpdateController.run(manual: Boolean) = apply { check(manual) }.state.first { !it.checking }

    private fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Test fun aManualCheckExposesFeedbackAndAnAutomaticOneStaysSilent() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(100, 0, url))
            val current = AppUpdateController(repo, FakeEnvironment(100), scope)
            current.run(manual = true).let { assertEquals(upToDate, it.feedback); assertFalse(it.checkFailed); assertFalse(it.showPrompt); assertNull(it.update) }
            current.run(manual = false).let { assertNull(it.feedback); assertFalse(it.checkFailed) }

            repo.update = null
            current.run(manual = true).let { assertEquals(failure, it.feedback); assertTrue(it.checkFailed); assertTrue(it.manual) }
            current.run(manual = false).let { assertNull(it.feedback); assertFalse(it.checkFailed); assertFalse(it.manual) }

            repo.update = AppUpdate(140, 0, url)
            current.run(manual = true).let { assertNull(it.feedback); assertTrue(it.showPrompt); assertEquals(repo.update, it.update) }
        } finally { scope.cancel() }
    }

    @Test fun anErrorOrATimeoutIsAFailedCheckNotACrash() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(140, 0, url))
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            for (error in listOf<Throwable>(IllegalStateException("offline"), runCatching { withTimeout(1) { awaitCancellation() } }.exceptionOrNull()!!)) {
                repo.fetchError = error
                state.run(manual = true).let { assertEquals(failure, it.feedback); assertTrue(it.checkFailed); assertFalse(it.showPrompt) }
                state.run(manual = false).let { assertNull(it.feedback); assertFalse(it.checkFailed) }
            }
        } finally { scope.cancel() }
    }

    @Test fun anUnconfiguredVersionNeverFetchesAndAManualCheckReportsAFailure() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(140, 0, url))
            val state = AppUpdateController(repo, FakeEnvironment(null), scope)
            state.run(manual = false).let { assertFalse(it.showPrompt); assertNull(it.update) }
            state.run(manual = true).let { assertEquals(failure, it.feedback); assertTrue(it.checkFailed) }
            assertEquals(0, repo.fetches)
        } finally { scope.cancel() }
    }

    @Test fun aManualCheckJoinsTheAutomaticOneThatIsAlreadyRunning() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(140, 0, url)).apply { gate = CompletableDeferred() }
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            state.check()
            assertTrue(state.state.value.checking)
            state.check(manual = true)
            repo.gate!!.complete(Unit)
            val result = state.state.first { !it.checking }
            assertEquals(1, repo.fetches)
            assertTrue(result.manual)
        } finally { scope.cancel() }
    }

    @Test fun theDismissedVersionIsReadOnceAndAFailedWriteStillHidesThePrompt() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(140, 0, url), dismissedStored = 130).apply { dismissError = IllegalStateException("disk full") }
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            assertTrue(state.run(manual = false).showPrompt)          // a stored dismissal of an older version does not hide 140
            state.dismiss()
            assertFalse(state.state.value.showPrompt)
            state.run(manual = false).let { assertFalse(it.showPrompt) }
            assertEquals(1, repo.dismissReads)
            assertEquals(1, repo.dismissWrites)
        } finally { scope.cancel() }
    }

    @Test fun aRequiredUpdateCannotBeDismissedAndKeepsPrompting() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo(AppUpdate(140, 120, url))
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            assertTrue(state.run(manual = false).showPrompt)
            state.dismiss()
            assertTrue(state.state.value.showPrompt)
            assertEquals(0, repo.dismissWrites)
            assertTrue(state.run(manual = false).showPrompt)
        } finally { scope.cancel() }
    }

    @Test fun aFailedCheckKeepsARequiredUpdateInForce() = runBlocking {
        val scope = scope()
        try {
            val required = AppUpdate(140, 120, url)
            val repo = Repo(required)
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            state.run(manual = false)
            repo.fetchError = IllegalStateException("offline")
            state.run(manual = false).let { assertTrue(it.showPrompt); assertEquals(required, it.update); assertNull(it.feedback) }
            repo.fetchError = null
            repo.update = null                                          // an unusable answer is a failed check too
            state.run(manual = false).let { assertTrue(it.showPrompt); assertEquals(required, it.update) }
            repo.update = AppUpdate(140, 0, url)                        // the server lifts the requirement
            state.run(manual = false).let { assertFalse(it.update!!.isRequired(100)) }
        } finally { scope.cancel() }
    }

    @Test fun aFailedAutomaticCheckKeepsTheOfferButAManualOneReportsTheFailure() = runBlocking {
        val scope = scope()
        try {
            val offer = AppUpdate(140, 0, url)
            val repo = Repo(offer)
            val state = AppUpdateController(repo, FakeEnvironment(100), scope)
            state.run(manual = false)
            repo.fetchError = IllegalStateException("offline")
            state.run(manual = false).let { assertTrue(it.showPrompt); assertEquals(offer, it.update); assertNull(it.feedback) }
            state.run(manual = true).let { assertNull(it.update); assertEquals(failure, it.feedback) }
        } finally { scope.cancel() }
    }

    @Test fun anOfflineColdStartEnforcesOnlyAStillRequiredKnownUpdate() = runBlocking {
        val scope = scope()
        try {
            val repo = Repo().apply { fetchError = IllegalStateException("offline"); known = AppUpdate(140, 120, url) }
            suspend fun start(version: Long) = AppUpdateController(repo, FakeEnvironment(version), scope).run(manual = false)
            start(100).let { assertTrue(it.showPrompt); assertEquals(repo.known, it.update) }
            start(120).let { assertFalse(it.showPrompt); assertNull(it.update) }
            start(140).let { assertFalse(it.showPrompt); assertNull(it.update) }
            repo.knownError = IllegalStateException("database")
            start(100).let { assertFalse(it.showPrompt); assertFalse(it.checking) }
        } finally { scope.cancel() }
    }

    @Test fun theInstallerStagesThatCountAsBusy() {
        val busy = InstallationStage.entries.filter { InstallationState(stage = it).busy }
        assertEquals(
            listOf(InstallationStage.Starting, InstallationStage.Downloading, InstallationStage.Verifying, InstallationStage.Installing),
            busy,
        )
        assertFalse(InstallationState(error = "x").busy)
        assertFalse(InstallationState(stage = InstallationStage.Ready).busy)
    }
}
