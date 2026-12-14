package com.coffeepeek.admin.sandbox

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import com.coffeepeek.admin.sandbox.backend.SandboxAuthPolicy
import com.coffeepeek.admin.sandbox.backend.SandboxCities
import com.coffeepeek.admin.sandbox.backend.SandboxContributions
import com.coffeepeek.admin.sandbox.backend.SandboxDiscovery
import com.coffeepeek.admin.sandbox.backend.SandboxFeed
import com.coffeepeek.admin.sandbox.backend.SandboxScenario
import com.coffeepeek.admin.sandbox.backend.SandboxStaffStation
import com.coffeepeek.admin.sandbox.backend.SandboxUpdatePolicy
import com.coffeepeek.admin.sandbox.backend.StaffTrial
import com.coffeepeek.admin.sandbox.backend.TrialAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class SandboxOwner : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
internal data class SandboxState(val owner: SandboxOwner = SandboxOwner(), val controls: Boolean = false,
    val scenario: SandboxScenario = SandboxScenario.Ready, val updatePolicy: SandboxUpdatePolicy = SandboxUpdatePolicy.UpToDate,
    val cities: SandboxCities = SandboxCities.Single, val authPolicy: SandboxAuthPolicy = SandboxAuthPolicy.Works,
    val feed: SandboxFeed = SandboxFeed.Single, val contributions: SandboxContributions = SandboxContributions.Seeded,
    val discovery: SandboxDiscovery = SandboxDiscovery.Seeded)

/** Debug controls only. The actual application owns navigation and feature ViewModels. */
internal class SandboxViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(SandboxState())
    val state = mutableState.asStateFlow()
    /** Shows the fixtures chosen at launch without re-creating the app. */
    fun fixtures(updatePolicy: SandboxUpdatePolicy, cities: SandboxCities, authPolicy: SandboxAuthPolicy = state.value.authPolicy, feed: SandboxFeed = state.value.feed,
        contributions: SandboxContributions = state.value.contributions, discovery: SandboxDiscovery = state.value.discovery) {
        mutableState.value = state.value.copy(updatePolicy = updatePolicy, cities = cities, authPolicy = authPolicy, feed = feed, contributions = contributions, discovery = discovery)
    }
    fun controls(show: Boolean) { mutableState.value = state.value.copy(controls = show) }
    fun refresh(scenario: SandboxScenario, updatePolicy: SandboxUpdatePolicy = state.value.updatePolicy, cities: SandboxCities = state.value.cities,
        authPolicy: SandboxAuthPolicy = state.value.authPolicy, feed: SandboxFeed = state.value.feed,
        contributions: SandboxContributions = state.value.contributions, discovery: SandboxDiscovery = state.value.discovery) {
        val previous = state.value.owner
        mutableState.value = SandboxState(scenario = scenario, updatePolicy = updatePolicy, cities = cities, authPolicy = authPolicy, feed = feed, contributions = contributions, discovery = discovery)
        previous.viewModelStore.clear()
    }
    private val station = SandboxStaffStation(SystemClock::elapsedRealtime)
    val staff = station.state

    fun staffAction(shown: StaffTrial, action: TrialAction) {
        viewModelScope.launch { station.dispatch(shown, action) }
    }

    override fun onCleared() {
        station.close()
        state.value.owner.viewModelStore.clear()
    }
}
