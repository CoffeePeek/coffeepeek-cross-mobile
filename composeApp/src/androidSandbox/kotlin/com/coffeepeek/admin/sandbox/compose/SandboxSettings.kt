package com.coffeepeek.admin.sandbox.compose

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.SandboxPlace
import com.coffeepeek.admin.sandbox.SandboxSwitches
import com.coffeepeek.admin.sandbox.SandboxUpdateDelivery
import com.coffeepeek.admin.sandbox.backend.SandboxAuthPolicy
import com.coffeepeek.admin.sandbox.backend.SandboxContributions
import com.coffeepeek.admin.sandbox.backend.SandboxModes
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.admin.theme.ThemeManager
import com.coffeepeek.admin.theme.ThemeMode
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons

internal class SandboxChoice(val text: SandboxText, val select: () -> Unit)

/**
 * One row of the panel. The first choice is the ordinary behaviour; [special] rows are listed on top while another one is on.
 * A choice that [reopens] the app closes the panel, the others change at once.
 */
internal class SandboxSetting(val icon: ImageVector, @param:StringRes val title: Int, @param:StringRes val about: Int,
    val choices: List<SandboxChoice>, val selected: Int, val special: Boolean = true, val reopens: Boolean = true) {
    val changed get() = special && selected != 0
}

internal class SandboxGroup(@param:StringRes val title: Int, val settings: List<SandboxSetting>)

/** What the panel shows; the actions go to [SandboxSwitches]. */
internal data class SandboxPanelState(val modes: SandboxModes = SandboxModes(), val signedIn: Boolean = true,
    val delivery: SandboxUpdateDelivery = SandboxUpdateDelivery.Succeeds, val theme: ThemeMode = ThemeMode.SYSTEM)

internal fun SandboxPanelState.groups(switches: SandboxSwitches?) = listOf(
    SandboxGroup(R.string.sandbox_group_account, listOf(account(switches), data(switches))),
    SandboxGroup(R.string.sandbox_group_failures, screens(switches)),
    SandboxGroup(R.string.sandbox_group_update, listOf(version(switches), delivery(switches))),
    SandboxGroup(R.string.sandbox_group_tools, listOf(theme())),
)

private fun SandboxPanelState.account(switches: SandboxSwitches?) = SandboxSetting(CoffeePeekIcons.User,
    R.string.sandbox_account_title, R.string.sandbox_account_about, listOf(
        SandboxChoice(SandboxText(R.string.sandbox_account_signed_in, R.string.sandbox_account_signed_in_effect)) { switches?.account(true) },
        SandboxChoice(SandboxText(R.string.sandbox_account_guest, R.string.sandbox_account_guest_effect)) { switches?.account(false) },
    ), if (signedIn) 0 else 1, special = false)

private fun SandboxPanelState.data(switches: SandboxSwitches?) = SandboxSetting(CoffeePeekIcons.CoffeeBean,
    R.string.sandbox_data_title, R.string.sandbox_data_about, listOf(
        SandboxChoice(SandboxText(R.string.sandbox_data_full, R.string.sandbox_data_full_effect)) { switches?.data(true) },
        SandboxChoice(SandboxText(R.string.sandbox_data_empty, R.string.sandbox_data_empty_effect)) { switches?.data(false) },
    ), if (modes.populated) 0 else 1)

private fun SandboxPanelState.screens(switches: SandboxSwitches?) = listOf(
    setting(CoffeePeekIcons.Globe, R.string.sandbox_server_title, R.string.sandbox_server_about, modes.scenario, { it.text() }) {
        switches?.modes(modes.copy(scenario = it), SandboxPlace.Search)
    },
    setting(CoffeePeekIcons.Map, R.string.sandbox_discovery_title, R.string.sandbox_discovery_about, modes.discovery, { it.text() }) {
        switches?.modes(modes.copy(discovery = it), SandboxPlace.Search)
    },
    setting(CoffeePeekIcons.Community, R.string.sandbox_feed_title, R.string.sandbox_feed_about, modes.feed, { it.text() }) {
        switches?.modes(modes.copy(feed = it), SandboxPlace.Feed)
    },
    setting(CoffeePeekIcons.FileText, R.string.sandbox_submissions_title, R.string.sandbox_submissions_about, modes.contributions, { it.text() }) {
        switches?.modes(modes.copy(contributions = it), it.place())
    },
    setting(CoffeePeekIcons.Location, R.string.sandbox_cities_title, R.string.sandbox_cities_about, modes.cities, { it.text() }) {
        switches?.modes(modes.copy(cities = it), SandboxPlace.Cities)
    },
    setting(CoffeePeekIcons.Trophy, R.string.sandbox_rating_title, R.string.sandbox_rating_about, modes.rating, { it.text() }) {
        switches?.modes(modes.copy(rating = it), SandboxPlace.Profile)
    },
    setting(CoffeePeekIcons.Lock, R.string.sandbox_auth_title, R.string.sandbox_auth_about, modes.authPolicy, { it.text() }) {
        switches?.modes(modes.copy(authPolicy = it), it.place())
    },
)

private fun SandboxPanelState.version(switches: SandboxSwitches?) =
    setting(CoffeePeekIcons.Sparkle, R.string.sandbox_version_title, R.string.sandbox_version_about, modes.updatePolicy, { it.text() }) {
        switches?.modes(modes.copy(updatePolicy = it), if (it == SandboxUpdatePolicy.Failure) SandboxPlace.Settings else SandboxPlace.Search)
    }

private fun SandboxPanelState.delivery(switches: SandboxSwitches?) =
    setting(CoffeePeekIcons.Archive, R.string.sandbox_delivery_title, R.string.sandbox_delivery_about, delivery, { it.text() }, reopens = false) {
        switches?.installer?.delivery?.value = it
    }

private fun SandboxPanelState.theme() =
    setting(CoffeePeekIcons.ThemeSystem, R.string.sandbox_theme_title, R.string.sandbox_theme_about, theme, { it.text() }, special = false, reopens = false) {
        ThemeManager.setTheme(it)
    }

private fun SandboxContributions.place() = if (this == SandboxContributions.SubmitFailure) SandboxPlace.NewShop else SandboxPlace.Submissions

private fun SandboxAuthPolicy.place() = when (this) {
    SandboxAuthPolicy.EmailTaken, SandboxAuthPolicy.RegistrationFailure -> SandboxPlace.Registration
    SandboxAuthPolicy.RecoveryFailure -> SandboxPlace.PasswordRecovery
    SandboxAuthPolicy.Works, SandboxAuthPolicy.WrongPassword, SandboxAuthPolicy.UsernameSelectionRequired -> SandboxPlace.SignIn
}

private inline fun <reified T : Enum<T>> setting(icon: ImageVector, @StringRes title: Int, @StringRes about: Int, selected: T,
    text: (T) -> SandboxText, special: Boolean = true, reopens: Boolean = true, crossinline select: (T) -> Unit) =
    SandboxSetting(icon, title, about, enumValues<T>().map { value -> SandboxChoice(text(value)) { select(value) } }, selected.ordinal, special, reopens)
