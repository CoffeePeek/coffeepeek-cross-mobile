package com.coffeepeek.admin.di.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.config.AppConfig
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.admin.settings.CityPreference
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.component.LocalFloatingNavClearance
import com.coffeepeek.admin.ui.screen.profile.SettingsScreenRenderer
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.discovery.api.PublicDiscoveryCatalogs
import com.coffeepeek.feature.settings.api.CityEntry
import com.coffeepeek.feature.settings.api.LanguageEntry
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.api.SettingsAppInfo
import com.coffeepeek.feature.settings.api.SettingsEntry
import com.coffeepeek.feature.settings.api.SettingsSlots
import com.coffeepeek.feature.settings.api.ThemeEntry
import com.coffeepeek.feature.settings.api.UsagePolicyEntry
import com.coffeepeek.feature.settings.impl.createCityEntry
import com.coffeepeek.feature.settings.impl.createLanguageEntry
import com.coffeepeek.feature.settings.impl.createSettingsEntry
import com.coffeepeek.feature.settings.impl.createThemeEntry
import com.coffeepeek.feature.settings.impl.createUsagePolicyEntry

/** The Settings tab and sub-screens on the migrated entries; Android and iOS differ only in how a short message is shown. Android routes the theme, city and usage-policy screens to the migrated entries; navigation and the ports' targets stay app-owned. */
internal class FeatureSettingsScreenRenderer(
    private val tab: SettingsEntry,
    private val theme: ThemeEntry,
    private val language: LanguageEntry,
    private val city: CityEntry,
    private val policy: UsagePolicyEntry,
) : SettingsScreenRenderer {
    private val openLogin = { Navigator.navigate(Navigator.Screen.Auth) }
    private val openRegistration = { Navigator.navigate(Navigator.Screen.Register) }

    @Composable
    override fun Tab() = tab.Content(
        onAddShop = { Navigator.navigate(Navigator.Screen.AddShop) },
        onAddRoaster = { Navigator.navigate(Navigator.Screen.AddRoaster) },
        onCity = { Navigator.navigate(Navigator.Screen.CitySettings) },
        onTheme = { Navigator.navigate(Navigator.Screen.ThemeSettings) },
        onLanguage = { Navigator.navigate(Navigator.Screen.LanguageSettings) },
        onUsagePolicy = { Navigator.navigate(Navigator.Screen.UsagePolicy) },
        onLogin = openLogin,
        onRegister = openRegistration,
        modifier = Modifier,
        bottomClearance = LocalFloatingNavClearance.current,
    )

    @Composable
    override fun GuestCard() = tab.GuestCard(onLogin = openLogin, onRegister = openRegistration)

    @Composable
    override fun Theme() = theme.Content(onBack = Navigator::popBack, modifier = Modifier)

    @Composable
    override fun Language() = language.Content(onBack = Navigator::popBack, modifier = Modifier)

    @Composable
    override fun City() = city.Content(onBack = Navigator::popBack, modifier = Modifier)

    @Composable
    override fun UsagePolicy() = policy.Content(onBack = Navigator::popBack, modifier = Modifier)
}

internal fun featureSettingsScreenRenderer(
    catalogs: PublicDiscoveryCatalogs, cityPreference: CityPreference, sessions: SessionReader, updates: AppUpdateController, language: LanguagePort,
    /** A short message that does not take focus: a toast on Android. */
    notify: (String) -> Unit,
): FeatureSettingsScreenRenderer {
    val theme = AppThemePort()
    val cities = AppCityPort(catalogs, cityPreference)
    val external = AppSettingsExternalActions()
    return FeatureSettingsScreenRenderer(
        tab = createSettingsEntry(
            account = AppSettingsAccountPort(sessions), theme = theme, language = language, cities = cities, updates = AppUpdateCheckPort(updates),
            external = external, appInfo = SettingsAppInfo(AppConfig.versionName, updates.checksEnabled),
            slots = SettingsSlots(
                notify = notify,
                notificationPreference = { label, description ->
                    org.koin.compose.koinInject<com.coffeepeek.admin.ui.screen.notifications.NotificationsRenderer>().Preference(label, description)
                },
                accountSwitch = {
                    org.koin.compose.koinInject<com.coffeepeek.feature.ownership.api.BusinessOwnershipEntry>().AccountSwitch()
                    com.coffeepeek.admin.di.loyalty.LocalLoyaltyAppSlots.current.register()
                },
            ),
        ),
        theme = createThemeEntry(theme),
        language = createLanguageEntry(language),
        city = createCityEntry(cities),
        policy = createUsagePolicyEntry(AppUsageConsentPort(), external),
    )
}
