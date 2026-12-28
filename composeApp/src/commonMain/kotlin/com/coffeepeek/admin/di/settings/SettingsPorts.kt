package com.coffeepeek.admin.di.settings

import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.AnalyticsConsent
import com.coffeepeek.admin.analytics.AnalyticsService
import com.coffeepeek.admin.di.attribution.SharePlacement
import com.coffeepeek.feature.appupdate.impl.UpdateCoordinator
import com.coffeepeek.feature.appupdate.impl.UpdatePhase
import com.coffeepeek.admin.legal.LegalUrls
import com.coffeepeek.admin.settings.CityPreference
import com.coffeepeek.admin.theme.ThemeManager
import com.coffeepeek.admin.utils.COFFEEPEEK_SHARE_TEXT
import com.coffeepeek.admin.utils.OpenInBrowser
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.admin.utils.appReviewUrl
import com.coffeepeek.admin.config.AppConfig
import com.coffeepeek.feature.discovery.api.PublicDiscoveryCatalogs
import com.coffeepeek.feature.settings.api.CityPort
import com.coffeepeek.feature.settings.api.SettingsAccountPort
import com.coffeepeek.feature.settings.api.SettingsExternalActions
import com.coffeepeek.feature.settings.api.ThemePort
import com.coffeepeek.feature.settings.api.AppUpdatePort
import com.coffeepeek.feature.settings.api.UsageConsentPort
import com.coffeepeek.feature.settings.domain.SettingsCity
import com.coffeepeek.feature.settings.domain.UpdateRowState
import com.coffeepeek.feature.settings.domain.UpdateStep
import com.coffeepeek.feature.settings.domain.UsageConsentState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import com.coffeepeek.admin.theme.ThemeMode as AppThemeMode
import com.coffeepeek.feature.settings.domain.ThemeMode as SettingsThemeMode

/** Adapter over the process-wide [ThemeManager], which the app root and the iOS shell also read. */
internal class AppThemePort : ThemePort {
    override fun current() = ThemeManager.themeMode.value.toSettings()
    override fun observe(): Flow<SettingsThemeMode> = ThemeManager.themeMode.map { it.toSettings() }
    override fun set(mode: SettingsThemeMode) = ThemeManager.setTheme(mode.toApp())
}

internal fun AppThemeMode.toSettings() = when (this) {
    AppThemeMode.SYSTEM -> SettingsThemeMode.SYSTEM
    AppThemeMode.LIGHT -> SettingsThemeMode.LIGHT
    AppThemeMode.DARK -> SettingsThemeMode.DARK
}

internal fun SettingsThemeMode.toApp() = when (this) {
    SettingsThemeMode.SYSTEM -> AppThemeMode.SYSTEM
    SettingsThemeMode.LIGHT -> AppThemeMode.LIGHT
    SettingsThemeMode.DARK -> AppThemeMode.DARK
}

/** Load the catalog, then resolve the saved city against it (only on success). */
internal class AppCityPort(
    private val catalogs: PublicDiscoveryCatalogs,
    private val preference: CityPreference,
) : CityPort {
    override fun observeSelectedCityId(): Flow<String?> = preference.selected.map { it?.id }.distinctUntilChanged()

    override suspend fun loadCities(): Result<List<SettingsCity>> = catalogs.cities().map { cities ->
        preference.resolve(cities.map { it.id })
        cities.map { SettingsCity(it.id, it.name) }
    }

    override suspend fun select(cityId: String) = preference.select(cityId)
}

/** Signed in = an active session that has a user id. */
internal class AppSettingsAccountPort(private val sessions: SessionReader) : SettingsAccountPort {
    override fun isSignedIn(): Boolean = signedIn(sessions.peekSession())
    override fun observeSignedIn(): Flow<Boolean> = sessions.observeSession().map(::signedIn).distinctUntilChanged()
    private fun signedIn(session: com.coffeepeek.core.session.Session?) = sessions.isActiveSession(session) && session?.userId != null
}

/** The row exists only for a signed-in user with analytics ready; the service is read when observed. */
internal class AppUsageConsentPort(private val service: () -> AnalyticsService? = { Analytics.service }) : UsageConsentPort {
    override fun observe(): Flow<UsageConsentState> = service()?.state
        ?.map { UsageConsentState(available = it.authReady && !it.userId.isNullOrBlank(), accepted = it.consent == AnalyticsConsent.Accepted, syncFailed = it.preferenceSyncFailed) }
        ?.distinctUntilChanged()
        ?: flowOf(UsageConsentState.Unavailable)

    override suspend fun set(accepted: Boolean) {
        service()?.setConsent(if (accepted) AnalyticsConsent.Accepted else AnalyticsConsent.Declined)
    }
}

/** The same status the update toast shows, reduced to what the row needs. */
internal class AppUpdateRowPort(private val updates: UpdateCoordinator) : AppUpdatePort {
    override fun observe(): Flow<UpdateRowState> = updates.status.map { UpdateRowState(it.phase.toStep(), it.progress) }.distinctUntilChanged()
    override fun activate() = updates.perform()
}

internal fun UpdatePhase.toStep() = when (this) {
    UpdatePhase.Idle -> UpdateStep.Idle
    UpdatePhase.Checking -> UpdateStep.Checking
    UpdatePhase.UpToDate -> UpdateStep.UpToDate
    UpdatePhase.Available -> UpdateStep.Available
    UpdatePhase.Starting, UpdatePhase.Downloading, UpdatePhase.Verifying -> UpdateStep.Downloading
    UpdatePhase.Ready -> UpdateStep.Ready
    UpdatePhase.Installing -> UpdateStep.Installing
    UpdatePhase.CheckFailed -> UpdateStep.CheckFailed
    UpdatePhase.DownloadFailed -> UpdateStep.DownloadFailed
    UpdatePhase.InstallFailed -> UpdateStep.InstallFailed
}

internal class AppSettingsExternalActions(
    private val openUrl: (String) -> Unit = { OpenInBrowser.openInBrowser(it) },
    private val shareText: (String) -> Unit = { com.coffeepeek.admin.di.attribution.AppAttribution.shareTextAction(it, SharePlacement.Settings) },
    private val reviewUrl: String? = appReviewUrl(AppConfig.updatePlatform, AppConfig.updateChannel),
) : SettingsExternalActions {
    override val canRateApp: Boolean = reviewUrl != null
    override fun openSupport() = openUrl(SUPPORT_URL)
    override fun openTerms() = openUrl(LegalUrls.TERMS)
    override fun openPrivacy() = openUrl(LegalUrls.PRIVACY)
    override fun shareApp() = shareText(COFFEEPEEK_SHARE_TEXT)
    override fun rateApp() { reviewUrl?.let(openUrl) }

    internal companion object { const val SUPPORT_URL = "https://coffeepeek.by/support" }
}
