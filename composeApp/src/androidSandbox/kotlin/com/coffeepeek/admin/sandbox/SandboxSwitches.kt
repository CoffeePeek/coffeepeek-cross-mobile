package com.coffeepeek.admin.sandbox

import androidx.lifecycle.viewModelScope
import com.coffeepeek.admin.sandbox.backend.SandboxModes
import com.coffeepeek.admin.sandbox.backend.apply
import com.coffeepeek.feature.appupdate.impl.AppUpdateController
import com.coffeepeek.feature.ownership.api.BusinessOwnershipEntry
import kotlinx.coroutines.launch

/** What the panel does: switches the fake server and opens the app where the change is visible. */
internal class SandboxSwitches(private val application: SandboxApplication, private val model: SandboxViewModel,
    private val updates: AppUpdateController, private val business: BusinessOwnershipEntry, val installer: SandboxUpdateInstaller) {
    private val current get() = model.state.value.modes

    fun modes(modes: SandboxModes, place: SandboxPlace) {
        val previous = current
        if (modes.needsRestart(previous)) return application.restart(modes, place)
        model.viewModelScope.launch {
            // The business tabs replace Search and Feed, so the chosen screen would never open.
            if (business.accountSwitchState.value.businessMode) business.switchAccountMode()
            switch(modes, previous, place)
        }
    }

    private fun switch(modes: SandboxModes, previous: SandboxModes, place: SandboxPlace) {
        application.backend.apply(modes, previous)
        if (place.guest) application.sessions.applySession(null)
        model.reopen(modes)
        if (modes.updatePolicy != previous.updatePolicy) {
            // A leftover fake transfer would hide the version chosen next.
            installer.cancel()
            updates.check()
        }
        place.open()
    }

    /** Everything as after the installation; the modes return to the ordinary ones too. */
    fun data(populated: Boolean) {
        application.backend.reset(populated)
        modes(SandboxModes(populated = populated), SandboxPlace.Search)
    }

    /** A check of the sign-in forms leaves a guest behind, so the account returns as well. */
    fun ordinary() {
        if (application.sessions.peekSession() == null) application.sessions.login()
        installer.delivery.value = SandboxUpdateDelivery.Succeeds
        modes(SandboxModes(), SandboxPlace.Search)
    }

    fun account(signedIn: Boolean) {
        if (signedIn) application.sessions.login() else application.sessions.applySession(null)
        model.reopen(current)
    }
}
