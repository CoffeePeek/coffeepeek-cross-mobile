package com.coffeepeek.admin.di.system

import com.coffeepeek.admin.di.appupdate.IosAppUpdate
import com.coffeepeek.admin.di.appupdate.StoreUpdateInstaller
import com.coffeepeek.admin.di.appupdate.toToast
import com.coffeepeek.admin.di.homecheckin.IosGuestOnboarding
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import com.coffeepeek.feature.appupdate.impl.UpdatePhase
import com.coffeepeek.feature.appupdate.impl.UpdateStatus
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.domain.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class IosRootModalsTest {
    private val dispatcher = StandardTestDispatcher()
    private val language = object : LanguagePort {
        override fun current() = AppLanguage.RUSSIAN
        override fun observe() = MutableStateFlow(current())
        override suspend fun set(language: AppLanguage) = Result.success(Unit)
    }
    @BeforeTest fun before() = Dispatchers.setMain(dispatcher)
    @AfterTest fun after() = Dispatchers.resetMain()

    @Test fun onboardingFinishesOnlyOnceAndClosedPresentationCannotNavigate() {
        val routes = mutableListOf<Navigator.Screen?>()
        val model = IosGuestOnboarding(language, routes::add)
        model.signIn()
        model.register()
        model.continueAsGuest()
        assertEquals(listOf<Navigator.Screen?>(Navigator.Screen.Auth), routes)
        model.close()
        val closed = IosGuestOnboarding(language, routes::add)
        closed.close()
        closed.register()
        assertEquals(1, routes.size)
    }

    @Test fun theRequiredWindowUsesTheExistingInstallerAndClosedActionsAreRevoked() = runTest(dispatcher) {
        val installer = Installer()
        val model = IosAppUpdate(update, installer, language)
        model.openStore()
        assertEquals(update, installer.opened)
        installer.opened = null
        model.close()
        model.openStore()
        assertNull(installer.opened)
    }

    @Test fun theStoreInstallerReportsWhetherThePageOpened() = runTest(dispatcher) {
        val answers = mutableListOf<(Boolean) -> Unit>()
        val installer = StoreUpdateInstaller(backgroundScope, failure = { "failed" }) { _, finished -> answers += finished }
        installer.download(update)
        installer.download(update)
        assertEquals(1, answers.size)
        assertEquals(InstallationStage.Starting, installer.state.value.stage)
        answers.removeAt(0)(false)
        runCurrent()
        assertEquals("failed", installer.state.value.error)
        installer.download(update)
        answers.removeAt(0)(true)
        runCurrent()
        assertEquals(InstallationState(update, openedExternally = true), installer.state.value)
    }

    @Test fun theToastNamesTheStoreActionAndIsAbsentWhileHidden() {
        assertNull(UpdateStatus(UpdatePhase.Available).toToast("ru"))
        val offer = assertNotNull(UpdateStatus(UpdatePhase.Available, toastVisible = true).toToast("ru"))
        assertEquals("appupdate_app_store", offer.actionKey)
        assertFalse(offer.busy)
        val failed = assertNotNull(UpdateStatus(UpdatePhase.DownloadFailed, message = "failed", toastVisible = true).toToast("ru"))
        assertEquals("failed" to "appupdate_retry", failed.message to failed.actionKey)
        assertTrue(assertNotNull(UpdateStatus(UpdatePhase.Starting, toastVisible = true).toToast("ru")).busy)
    }

    private val update = AppUpdate(2, 2, "https://example.invalid/update")
    private class Installer : UpdateInstaller {
        override val state = MutableStateFlow(InstallationState())
        var opened: AppUpdate? = null
        override fun download(update: AppUpdate) { opened = update }
        override fun install() = Unit
        override fun cancel() = Unit
        override fun refresh() = Unit
    }
}
