package com.coffeepeek.feature.appupdate.impl

import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The one status behind the toast and the Settings row, and what their taps do. */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCoordinatorTest {
    private val offer = AppUpdate(140, 0, "https://example.com/app.apk")

    private class Repository(var update: AppUpdate?) : AppUpdateRepository {
        var dismissed: Long? = null
        override suspend fun fetch() = update
        override suspend fun lastKnown(): AppUpdate? = null
        override suspend fun dismissedVersion() = dismissed
        override suspend fun dismiss(version: Long) { dismissed = version }
    }

    private class Installer : UpdateInstaller {
        override val state = MutableStateFlow(InstallationState())
        val downloads = mutableListOf<AppUpdate>()
        var installs = 0
        override fun download(update: AppUpdate) { downloads += update; at(InstallationStage.Starting) }
        override fun install() { installs++; at(InstallationStage.Installing) }
        override fun cancel() = Unit
        override fun refresh() = Unit
        fun at(stage: InstallationStage, error: String? = null) {
            state.value = InstallationState(downloads.lastOrNull(), stage, 40, 100, error)
        }
    }

    private inner class Fixture(private val test: TestScope, update: AppUpdate?) {
        val repository = Repository(update)
        val installer = Installer()
        val controller = AppUpdateController(repository, FakeEnvironment(100), test.backgroundScope, minimumManualCheckMillis = 700)
        val updates = UpdateCoordinator(controller, installer, FakeEnvironment(100), test.backgroundScope)
        val status get() = updates.status.value
        fun settle() = test.runCurrent()
        fun perform() { updates.perform(); settle() }
        fun close() { updates.close(); settle() }
        fun installer(stage: InstallationStage, error: String? = null) { installer.at(stage, error); settle() }
        fun assertStatus(phase: UpdatePhase, visible: Boolean) = assertEquals(phase to visible, status.phase to status.toastVisible)
    }

    private fun fixture(update: AppUpdate?, body: Fixture.(TestScope) -> Unit) = runTest {
        Fixture(this, update).apply { settle(); body(this@runTest) }
    }

    @Test fun aManualCheckIsShownLongEnoughAndUpToDateHidesItselfButStaysInTheRow() = fixture(AppUpdate(100, 0, offer.url)) { test ->
        assertStatus(UpdatePhase.Idle, visible = false)
        perform()
        test.advanceTimeBy(699); settle()
        assertStatus(UpdatePhase.Checking, visible = true)
        test.advanceTimeBy(1); settle()
        assertStatus(UpdatePhase.UpToDate, visible = true)
        test.advanceTimeBy(4_001); settle()
        assertStatus(UpdatePhase.UpToDate, visible = false)
        perform()
        assertStatus(UpdatePhase.Checking, visible = true)
    }

    @Test fun anAutomaticCheckIsSilentUnlessItFindsAnUpdate() = fixture(null) {
        controller.check(); settle()
        assertStatus(UpdatePhase.Idle, visible = false)
        repository.update = offer
        controller.check(); settle()
        assertStatus(UpdatePhase.Available, visible = true)
    }

    @Test fun aFailedCheckStaysUntilRetried() = fixture(null) { test ->
        perform(); test.advanceTimeBy(60_000); settle()
        assertStatus(UpdatePhase.CheckFailed, visible = true)
        repository.update = offer
        perform(); test.advanceTimeBy(701); settle()
        assertStatus(UpdatePhase.Available, visible = true)
    }

    @Test fun theDownloadRunsToInstallationAndClosingItOnlyHidesItUntilItIsReady() = fixture(offer) {
        controller.check(); settle()
        perform()
        assertEquals(listOf(offer), installer.downloads)
        assertStatus(UpdatePhase.Starting, visible = true)
        assertNull(status.progress)
        installer(InstallationStage.Downloading)
        assertEquals(.4f, status.progress)
        close()
        assertStatus(UpdatePhase.Downloading, visible = false)
        installer(InstallationStage.Verifying)
        assertStatus(UpdatePhase.Verifying, visible = false)
        perform()
        assertStatus(UpdatePhase.Verifying, visible = true)
        assertEquals(1, installer.downloads.size)
        close()
        installer(InstallationStage.Ready)
        assertStatus(UpdatePhase.Ready, visible = true)
        perform()
        assertEquals(1, installer.installs)
        assertStatus(UpdatePhase.Installing, visible = true)
        assertNull(repository.dismissed)
    }

    @Test fun eachFailureRepeatsItsOwnStep() = fixture(offer) {
        controller.check(); settle(); perform()
        installer(InstallationStage.Available, "no network")
        assertStatus(UpdatePhase.DownloadFailed, visible = true)
        assertEquals("no network", status.message)
        close()
        assertStatus(UpdatePhase.DownloadFailed, visible = false)
        repository.update = offer.copy(versionCode = 141)
        controller.check(); settle()
        perform()
        assertEquals(listOf(140L, 141L), installer.downloads.map { it.versionCode })
        installer(InstallationStage.Ready, "blocked")
        assertStatus(UpdatePhase.InstallFailed, visible = true)
        perform()
        assertEquals(1, installer.installs)
    }

    @Test fun closingAnOfferMeansLaterButTheRowStillOffersIt() = fixture(offer) {
        controller.check(); settle(); close()
        assertStatus(UpdatePhase.Available, visible = false)
        assertEquals(140L, repository.dismissed)
        controller.check(); settle()
        assertStatus(UpdatePhase.Available, visible = false)
        perform()
        assertEquals(listOf(offer), installer.downloads)
    }

    @Test fun anUpdateOpenedInTheStoreIsNotOfferedAgainAndNotDismissed() = fixture(offer) {
        controller.check(); settle(); perform()
        installer.state.value = InstallationState(offer, openedExternally = true); settle()
        assertStatus(UpdatePhase.Available, visible = false)
        controller.check(); settle()
        assertStatus(UpdatePhase.Available, visible = false)
        assertNull(repository.dismissed)
    }

    @Test fun aRequiredUpdateNeverUsesTheToast() = fixture(offer.copy(minVersionCode = 120)) {
        controller.check(); settle()
        assertTrue(status.required)
        assertStatus(UpdatePhase.Available, visible = false)
        close()
        assertTrue(controller.state.value.showPrompt)
        perform()
        for (stage in InstallationStage.entries) {
            installer(stage)
            assertFalse(status.toastVisible)
        }
    }
}
