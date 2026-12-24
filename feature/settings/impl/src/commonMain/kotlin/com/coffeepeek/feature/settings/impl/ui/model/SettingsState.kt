package com.coffeepeek.feature.settings.impl.ui.model

import com.coffeepeek.feature.settings.domain.ThemeMode
import com.coffeepeek.feature.settings.domain.AppLanguage
import com.coffeepeek.feature.settings.domain.UpdateRowState

internal data class SettingsState(
    val signedIn: Boolean,
    val theme: ThemeMode,
    /** The selected city's name once the catalog is loaded; the row shows «Выберите» while it is `null`. */
    val cityName: String? = null,
    val update: UpdateRowState = UpdateRowState(),
    val language: AppLanguage = AppLanguage.ENGLISH,
) {
    /** The sign-in prompt is for guests only. */
    val showGuestCard: Boolean get() = !signedIn

    /** Add shop / add roaster are shown to everyone (production behaviour, owner decision 2). */
    val showAddRows: Boolean get() = true
}

internal sealed interface SettingsAction {
    /** Whatever the update row offers now: check, download, install or retry. */
    data object ActivateUpdate : SettingsAction
}
