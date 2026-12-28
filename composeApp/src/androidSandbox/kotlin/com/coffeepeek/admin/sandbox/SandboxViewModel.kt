package com.coffeepeek.admin.sandbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.coffeepeek.admin.sandbox.backend.SandboxModes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class SandboxOwner : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() }
internal data class SandboxState(val owner: SandboxOwner = SandboxOwner(), val controls: Boolean = false, val modes: SandboxModes = SandboxModes())

/** Debug controls only. The actual application owns navigation and feature ViewModels. */
internal class SandboxViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(SandboxState())
    val state = mutableState.asStateFlow()
    fun controls(show: Boolean) { mutableState.update { it.copy(controls = show) } }
    /** Shows the modes without re-creating the app. */
    fun show(modes: SandboxModes) { mutableState.update { it.copy(modes = modes) } }
    /** Closes the panel and opens the app anew, so that every screen loads with the chosen modes. */
    fun reopen(modes: SandboxModes) {
        val previous = state.value.owner
        mutableState.value = SandboxState(modes = modes)
        previous.viewModelStore.clear()
    }
    override fun onCleared() {
        state.value.owner.viewModelStore.clear()
    }
}
