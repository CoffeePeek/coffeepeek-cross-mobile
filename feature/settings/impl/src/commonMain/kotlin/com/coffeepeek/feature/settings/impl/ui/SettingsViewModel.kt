package com.coffeepeek.feature.settings.impl.ui

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.settings.api.CityPort
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.api.SettingsAccountPort
import com.coffeepeek.feature.settings.api.ThemePort
import com.coffeepeek.feature.settings.api.AppUpdatePort
import com.coffeepeek.feature.settings.domain.SettingsCity
import com.coffeepeek.feature.settings.impl.ui.model.SettingsAction
import com.coffeepeek.feature.settings.impl.ui.model.SettingsState
import kotlinx.coroutines.launch

/**
 * The tab's read-only summary: signed-in flag, theme, language, selected city name and the update row. Like the previous tab it loads the city catalog when
 * it is created (which also resolves the saved city), and loads it again when the selection points at a city it does not know yet, for example
 * after the city screen got the catalog on a retry.
 */
internal class SettingsViewModel(
    private val account: SettingsAccountPort,
    private val theme: ThemePort,
    private val city: CityPort,
    private val update: AppUpdatePort,
    private val language: LanguagePort,
) : MviViewModel<SettingsState, SettingsAction, Nothing>(
    SettingsState(account.isSignedIn(), theme.current(), language = language.current()),
) {
    private var cities: List<SettingsCity> = emptyList()
    private var selectedId: String? = null
    private var lastName: Pair<String?, String>? = null
    private var loading = false

    init {
        viewModelScope.launch { account.observeSignedIn().collect { signedIn -> updateState { copy(signedIn = signedIn) } } }
        viewModelScope.launch { theme.observe().collect { mode -> updateState { copy(theme = mode) } } }
        viewModelScope.launch { language.observe().collect { selected -> updateState { copy(language = selected) } } }
        viewModelScope.launch { update.observe().collect { state -> updateState { copy(update = state) } } }
        viewModelScope.launch {
            city.observeSelectedCityId().collect { id ->
                selectedId = id
                publishCity()
                if (id != null && cities.none { it.id == id }) loadCities()
            }
        }
        viewModelScope.launch { loadCities() }
    }

    /** The settings tab re-entering is the natural retry after a failed catalog load. */
    fun onScreenShown() {
        if (currentState.cityName == null && cities.isEmpty() && !loading) viewModelScope.launch { loadCities() }
    }

    override suspend fun handleActionInternal(action: SettingsAction) {
        when (action) {
            SettingsAction.ActivateUpdate -> update.activate()
        }
    }

    private suspend fun loadCities() {
        if (loading) return
        loading = true
        try {
            city.loadCities().onSuccess { list -> cities = list; publishCity() }
        } finally {
            loading = false
        }
    }

    private fun publishCity() {
        val resolved = cities.firstOrNull { it.id == selectedId }?.name
        // A failed catalog reload must not wipe the name of the city the user actually picked.
        if (resolved != null) lastName = selectedId to resolved
        updateState { copy(cityName = resolved ?: lastName?.takeIf { it.first == selectedId }?.second) }
    }
}
