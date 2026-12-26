package com.coffeepeek.feature.settings.impl.ui

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.settings.api.CityPort
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.api.SettingsAccountPort
import com.coffeepeek.feature.settings.api.ThemePort
import com.coffeepeek.feature.settings.api.AppUpdatePort
import com.coffeepeek.feature.settings.domain.SettingsCity
import com.coffeepeek.feature.settings.domain.AppLanguage
import com.coffeepeek.feature.settings.domain.ThemeMode
import com.coffeepeek.feature.settings.domain.UpdateRowState
import com.coffeepeek.feature.settings.domain.UpdateStep
import com.coffeepeek.feature.settings.impl.ui.model.SettingsAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private val minsk = SettingsCity("minsk", "Минск")
    private val brest = SettingsCity("brest", "Брест")

    private class Account(initial: Boolean) : SettingsAccountPort {
        val signedIn = MutableStateFlow(initial)
        override fun isSignedIn() = signedIn.value
        override fun observeSignedIn(): Flow<Boolean> = signedIn
    }

    private class Theme(initial: ThemeMode) : ThemePort {
        val mode = MutableStateFlow(initial)
        override fun current() = mode.value
        override fun observe(): Flow<ThemeMode> = mode
        override fun set(mode: ThemeMode) { this.mode.value = mode }
    }

    private class Language(initial: AppLanguage = AppLanguage.ENGLISH) : LanguagePort {
        val selected = MutableStateFlow(initial)
        override fun current() = selected.value
        override fun observe(): Flow<AppLanguage> = selected
        override suspend fun set(language: AppLanguage): Result<Unit> {
            selected.value = language
            return Result.success(Unit)
        }
    }

    private class Cities(var result: Result<List<SettingsCity>>) : CityPort {
        val selected = MutableStateFlow<String?>(null)
        var loads = 0
        override fun observeSelectedCityId(): Flow<String?> = selected
        override suspend fun loadCities(): Result<List<SettingsCity>> {
            loads++
            result.onSuccess { list -> if (selected.value == null) selected.value = list.firstOrNull()?.id }
            return result
        }
        override suspend fun select(cityId: String) { selected.value = cityId }
    }

    private class Updates : AppUpdatePort {
        val state = MutableStateFlow(UpdateRowState())
        var activations = 0
        override fun observe(): Flow<UpdateRowState> = state
        override fun activate() { activations++ }
    }

    private fun model(account: Account = Account(true), theme: Theme = Theme(ThemeMode.SYSTEM), cities: Cities = Cities(Result.success(listOf(minsk, brest))),
        updates: Updates = Updates(), language: Language = Language()) =
        SettingsViewModel(account, theme, cities, updates, language).also { store.put("settings", it) }

    @Test fun theTabStartsOnTheCurrentAccountThemeAndLanguageBeforeAnythingEmits() = runTest(dispatcher) {
        val vm = model(Account(false), Theme(ThemeMode.DARK), language = Language(AppLanguage.BELARUSIAN))
        assertFalse(vm.state.value.signedIn)
        assertEquals(ThemeMode.DARK, vm.state.value.theme)
        assertEquals(AppLanguage.BELARUSIAN, vm.state.value.language)
        assertNull(vm.state.value.cityName)
    }

    @Test fun rowRulesFollowTheSession() = runTest(dispatcher) {
        val account = Account(false); val vm = model(account); runCurrent()
        assertTrue(vm.state.value.showGuestCard); assertTrue(vm.state.value.showAddRows)
        account.signedIn.value = true; runCurrent()
        assertFalse(vm.state.value.showGuestCard); assertTrue(vm.state.value.showAddRows)
    }

    @Test fun theCatalogIsLoadedOnCreationAndTheSelectedCityNameIsShown() = runTest(dispatcher) {
        val cities = Cities(Result.success(listOf(minsk, brest))); val vm = model(cities = cities); runCurrent()
        assertEquals(1, cities.loads)
        assertEquals("Минск", vm.state.value.cityName)
        cities.selected.value = "brest"; runCurrent()
        assertEquals("Брест", vm.state.value.cityName)
        assertEquals(1, cities.loads)
    }

    @Test fun aFailedCatalogLeavesTheRowOnChooseUntilASelectionNeedsAReload() = runTest(dispatcher) {
        val cities = Cities(Result.failure(IllegalStateException("offline"))); val vm = model(cities = cities); runCurrent()
        assertNull(vm.state.value.cityName)
        // The city screen got the catalog later and selected a city: the tab asks for the list again and names it.
        cities.result = Result.success(listOf(minsk, brest))
        cities.selected.value = "brest"; runCurrent()
        assertEquals(2, cities.loads)
        assertEquals("Брест", vm.state.value.cityName)
    }

    @Test fun theThemeValueFollowsChangesMadeOnTheThemeScreen() = runTest(dispatcher) {
        val theme = Theme(ThemeMode.SYSTEM); val vm = model(theme = theme); runCurrent()
        theme.mode.value = ThemeMode.LIGHT; runCurrent()
        assertEquals(ThemeMode.LIGHT, vm.state.value.theme)
    }

    @Test
    fun theLanguageSummaryFollowsChangesMadeOnTheLanguageScreen() = runTest(dispatcher) {
        val language = Language()
        val vm = model(language = language)
        runCurrent()
        language.set(AppLanguage.BELARUSIAN)
        runCurrent()
        assertEquals(AppLanguage.BELARUSIAN, vm.state.value.language)
        assertEquals(ThemeMode.SYSTEM, vm.state.value.theme)
    }

    @Test fun theUpdateRowMirrorsThePortAndATapIsLeftToTheApp() = runTest(dispatcher) {
        val updates = Updates(); val vm = model(updates = updates); runCurrent()
        assertEquals(UpdateRowState(), vm.state.value.update)
        for (state in listOf(UpdateRowState(UpdateStep.Checking), UpdateRowState(UpdateStep.Downloading, .4f), UpdateRowState(UpdateStep.InstallFailed))) {
            updates.state.value = state; runCurrent()
            assertEquals(state, vm.state.value.update)
        }
        vm.onAction(SettingsAction.ActivateUpdate); runCurrent()
        assertEquals(1, updates.activations)
    }
}
