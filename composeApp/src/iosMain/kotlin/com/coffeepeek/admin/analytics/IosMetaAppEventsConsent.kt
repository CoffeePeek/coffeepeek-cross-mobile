package com.coffeepeek.admin.analytics

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Native SDK permission follows the same restored account preference, never PostHog SDK identity. */
class IosMetaAppEventsConsent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val current: IosMetaAppEventsConsentState get() = snapshot(Analytics.service?.state?.value)

    fun observe(receive: (IosMetaAppEventsConsentState) -> Unit): IosMetaAppEventsConsentObservation {
        val service = Analytics.service
        receive(current)
        return IosMetaAppEventsConsentObservation(service?.let {
            scope.launch { it.state.map(::snapshot).distinctUntilChanged().collect(receive) }
        })
    }

    fun close() = scope.cancel()

    private fun snapshot(state: AnalyticsState?) = IosMetaAppEventsConsentState(
        allowed = state != null && state.authReady && !state.userId.isNullOrBlank() && state.restored &&
            state.consentPersisted && !state.preferenceSyncFailed && state.foreground &&
            state.consent == AnalyticsConsent.Accepted,
    )
}

data class IosMetaAppEventsConsentState(val allowed: Boolean)

class IosMetaAppEventsConsentObservation internal constructor(private val job: Job?) {
    fun close() { job?.cancel() }
}
