@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.coffeepeek.admin.di.settings

import com.coffeepeek.admin.analytics.AnalyticsConsent
import com.coffeepeek.admin.analytics.analytics
import com.coffeepeek.admin.analytics.MemoryConsent
import com.coffeepeek.feature.appupdate.domain.AppUpdate
import com.coffeepeek.feature.appupdate.domain.AppUpdateRepository
import com.coffeepeek.feature.appupdate.domain.InstallationStage
import com.coffeepeek.feature.appupdate.domain.InstallationState
import com.coffeepeek.feature.appupdate.domain.UpdateInstaller
import com.coffeepeek.feature.appupdate.api.AppUpdateEnvironment
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.admin.legal.LegalUrls
import com.coffeepeek.admin.settings.CityPreference
import com.coffeepeek.admin.settings.FakeSettingRepository
import com.coffeepeek.admin.theme.ThemeManager
import com.coffeepeek.admin.utils.COFFEEPEEK_SHARE_TEXT
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionStore
import com.coffeepeek.feature.discovery.api.PublicCatalogOption
import com.coffeepeek.feature.discovery.api.PublicDiscoveryCatalogs
import com.coffeepeek.feature.settings.domain.SettingsCity
import com.coffeepeek.feature.settings.domain.ThemeMode
import com.coffeepeek.feature.settings.domain.UpdateRowState
import com.coffeepeek.feature.settings.domain.UpdateStep
import com.coffeepeek.feature.settings.domain.UsageConsentState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.coffeepeek.admin.theme.ThemeMode as AppThemeMode

class SettingsPortsTest {
    private suspend fun await(condition: () -> Boolean) =
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!condition()) delay(10) } }

    // --- theme -------------------------------------------------------------------------------------------------------------

    @Test fun themeMapsBothWaysAndDelegatesToTheGlobalManager() = runTest {
        val port = AppThemePort()
        for (mode in ThemeMode.entries) {
            port.set(mode)
            assertEquals(mode, port.current())
            assertEquals(AppThemeMode.valueOf(mode.name), ThemeManager.themeMode.value)
            assertEquals(mode, port.observe().first())
        }
        port.set(ThemeMode.SYSTEM)
    }

    // --- city --------------------------------------------------------------------------------------------------------------

    private class Catalogs(private val cities: Result<List<PublicCatalogOption>>) : PublicDiscoveryCatalogs {
        override suspend fun cities() = cities
        override suspend fun brewMethods(): Result<List<PublicCatalogOption>> = error("unused")
    }

    private val cities = listOf(PublicCatalogOption("minsk", "Минск"), PublicCatalogOption("grodno", "Гродно"))

    @Test fun loadingTheCatalogResolvesTheSavedCityAndReturnsTheCities() = runTest {
        val settings = FakeSettingRepository(mapOf("selected_city_id" to "removed"))
        val preference = CityPreference(settings)
        val port = AppCityPort(Catalogs(Result.success(cities)), preference)
        assertNull(port.observeSelectedCityId().first())
        assertEquals(listOf(SettingsCity("minsk", "Минск"), SettingsCity("grodno", "Гродно")), port.loadCities().getOrThrow())
        assertEquals("minsk", port.observeSelectedCityId().first())
        // The transient fallback stays in memory; the persisted choice is untouched.
        assertEquals("removed", settings.valueOf("selected_city_id"))
    }

    @Test fun aCatalogFailureChangesNothing() = runTest {
        val settings = FakeSettingRepository(mapOf("selected_city_id" to "grodno"))
        val port = AppCityPort(Catalogs(Result.failure(IllegalStateException("offline"))), CityPreference(settings))
        assertTrue(port.loadCities().isFailure)
        assertNull(port.observeSelectedCityId().first())
        assertEquals(emptyList(), settings.saves)
    }

    @Test fun selectingPersistsAndIgnoresBlankIds() = runTest {
        val settings = FakeSettingRepository()
        val port = AppCityPort(Catalogs(Result.success(cities)), CityPreference(settings))
        port.loadCities()
        port.select("grodno"); port.select("")
        assertEquals("grodno", port.observeSelectedCityId().first())
        assertEquals("grodno", settings.valueOf("manual_city_id"))
    }

    // --- account -----------------------------------------------------------------------------------------------------------

    private class Sessions(initial: Session?, private val active: (Session?) -> Boolean = { it != null }) : SessionStore {
        val state = MutableStateFlow(initial)
        override fun peekSession() = state.value
        override fun applySession(session: Session?) { state.value = session }
        override fun isActiveSession(session: Session?) = active(session)
        override suspend fun getSession() = state.value
        override suspend fun persistSession(session: Session?) { state.value = session }
        override suspend fun saveSession(session: Session?) { state.value = session }
        override suspend fun warmCache() = Unit
        override fun observeSession(): Flow<Session?> = state
        override suspend fun isLoggedIn() = state.value != null
    }

    @Test fun signedInNeedsAnActiveSessionWithAUserId() = runTest {
        assertTrue(AppSettingsAccountPort(Sessions(Session("t", null, "user"))).isSignedIn())
        assertFalse(AppSettingsAccountPort(Sessions(Session("t", null, null))).isSignedIn())
        assertFalse(AppSettingsAccountPort(Sessions(null)).isSignedIn())
        assertFalse(AppSettingsAccountPort(Sessions(Session("t", null, "user")) { false }).isSignedIn())
    }

    @Test fun theSignedInFlowReplaysAndEmitsOnlyChanges() = runTest {
        val sessions = Sessions(Session("t", null, "a"))
        val port = AppSettingsAccountPort(sessions)
        val seen = mutableListOf<Boolean>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { port.observeSignedIn().toList(seen) }
        sessions.state.value = Session("t2", null, "b")      // account switch: still signed in
        sessions.state.value = null
        sessions.state.value = Session("t3", null, "c")
        job.cancel()
        assertEquals(listOf(true, false, true), seen)
    }

    // --- consent -----------------------------------------------------------------------------------------------------------

    @Test fun withoutAnAnalyticsServiceTheConsentRowIsUnavailableAndTogglingDoesNothing() = runTest {
        val port = AppUsageConsentPort { null }
        assertEquals(UsageConsentState.Unavailable, port.observe().first())
        port.set(true)
    }

    @Test fun consentIsAvailableOnlyForASignedInUserAndFollowsTheToggle() = runTest {
        val store = MemoryConsent()
        val service = analytics(store)
        val port = AppUsageConsentPort { service }
        service.setForeground(true); service.restoreConsent()
        assertEquals(UsageConsentState(available = false, accepted = false), port.observe().first())

        service.syncIdentity("user-a"); runCurrent()
        assertEquals(UsageConsentState(available = true, accepted = false), port.observe().first())
        port.set(true)
        assertEquals(UsageConsentState(available = true, accepted = true), port.observe().first())
        assertEquals(AnalyticsConsent.Accepted, store.consent)
        port.set(false)
        assertEquals(UsageConsentState(available = true, accepted = false), port.observe().first())
        assertEquals(AnalyticsConsent.Declined, store.consent)

        service.syncIdentity(null); runCurrent()
        assertFalse(port.observe().first().available)
    }

    // --- update ------------------------------------------------------------------------------------------------------------

    private class Updates(var update: AppUpdate?) : AppUpdateRepository {
        override suspend fun fetch() = update
        override suspend fun lastKnown(): AppUpdate? = null
        override suspend fun dismissedVersion(): Long? = null
        override suspend fun dismiss(version: Long) = Unit
    }

    private class Installer : UpdateInstaller {
        override val state = MutableStateFlow(InstallationState())
        override fun download(update: AppUpdate) { state.value = InstallationState(update, InstallationStage.Downloading, 40, 100) }
        override fun install() = Unit
        override fun cancel() = Unit
        override fun refresh() = Unit
    }

    @Test fun theUpdateRowFollowsTheSharedStatusAndATapDoesItsNextStep() = runTest {
        val repository = Updates(AppUpdate(100, 0, "https://example.com/app.apk"))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val environment = object : AppUpdateEnvironment { override val versionCode: Long? = 100; override val platform = "android"; override val channel: String? = "play" }
        val port = AppUpdateRowPort(UpdateCoordinator(AppUpdateController(repository, environment, scope), Installer(), environment, scope))
        assertEquals(UpdateRowState(), port.observe().first())
        port.activate(); runCurrent()
        assertEquals(UpdateRowState(UpdateStep.UpToDate), port.observe().first())

        repository.update = null
        port.activate(); runCurrent()
        assertEquals(UpdateRowState(UpdateStep.CheckFailed), port.observe().first())

        repository.update = AppUpdate(200, 0, "https://example.com/app.apk")
        port.activate(); runCurrent()
        assertEquals(UpdateRowState(UpdateStep.Available), port.observe().first())
        port.activate(); runCurrent()
        assertEquals(UpdateRowState(UpdateStep.Downloading, .4f), port.observe().first())
        scope.cancel()
    }

    // --- external actions --------------------------------------------------------------------------------------------------

    @Test fun reviewActionIsUnavailableInDirectApkBuilds() {
        val opened = mutableListOf<String>()
        val actions = AppSettingsExternalActions(openUrl = opened::add, reviewUrl = null)
        assertEquals(false, actions.canRateApp)
        actions.rateApp()
        assertEquals(emptyList(), opened)
    }

    @Test fun reviewActionOpensGooglePlayInStoreBuilds() {
        val opened = mutableListOf<String>()
        val url = "https://play.google.com/store/apps/details?id=com.coffeepeek"
        val actions = AppSettingsExternalActions(openUrl = opened::add, reviewUrl = url)
        assertEquals(true, actions.canRateApp)
        actions.rateApp()
        assertEquals(listOf(url), opened)
    }

    @Test fun externalActionsUseTheExistingTargets() {
        val opened = mutableListOf<String>(); val shared = mutableListOf<String>()
        val actions = AppSettingsExternalActions(openUrl = opened::add, shareText = shared::add)
        actions.openSupport(); actions.openTerms(); actions.openPrivacy(); actions.shareApp()
        assertEquals(listOf("https://coffeepeek.by/support", LegalUrls.TERMS, LegalUrls.PRIVACY), opened)
        assertEquals(listOf(COFFEEPEEK_SHARE_TEXT), shared)
        assertEquals("https://coffeepeek.by/terms", LegalUrls.TERMS)
        assertEquals("https://coffeepeek.by/privacy", LegalUrls.PRIVACY)
    }
}
