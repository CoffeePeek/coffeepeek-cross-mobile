package com.coffeepeek.admin.di.homecheckin

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.homecheckin.impl.NativeHomeCheckInSession
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Root presentation of the home form; the shared flow owns its one creation intent. */
class IosCheckInFlow internal constructor(renderer: FeatureCheckInCreateFlowRenderer,
    private val language: LanguagePort, private val media: IosCatalogueMedia, private val accounts: SessionReader,
    private val onFinished: (saved: Boolean) -> Unit,
) {
    private val flow = renderer.nativeFlow(bean = null)
    private val store = ViewModelStore().apply { put("native-create-flow", flow) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val output = MutableStateFlow(IosCheckInFlowState())
    private var closed = false
    private var completed: GlobalCheckInDestination.Closed? = null
    private var editor: IosHomeCheckInEditor? = null

    init {
        scope.launch { flow.state.collectLatest { destination ->
            when (destination) {
                is GlobalCheckInDestination.Home -> home(destination)
                is GlobalCheckInDestination.Closed -> {
                    completed = destination
                    output.value = IosCheckInFlowState(finished = true)
                }
            }
        } }
    }
    fun current() = output.value
    fun observe(receive: (IosCheckInFlowState) -> Unit) = IosHomeCheckInObservation(scope.launch { output.collect(receive) })
    fun requestClose() {
        if (closed) return
        editor?.requestClose() ?: flow.cancel(flow.state.value)
    }
    /** Called after UIKit confirms dismissal, so the next route never races the old modal. */
    fun finishDismissal() {
        if (closed) return
        val outcome = completed?.let(flow::claim) ?: return
        completed = null
        onFinished(outcome == GlobalCheckInOutcome.Saved)
    }
    fun close() {
        if (closed) return
        closed = true
        completed = null
        editor?.revoke()
        editor = null
        output.value = IosCheckInFlowState(finished = true)
        scope.cancel()
        store.clear()
    }
    private suspend fun home(destination: GlobalCheckInDestination.Home): Nothing = coroutineScope {
        val native = (destination.entry as NativeHomeCheckInEntry).createNative(null, 0, flow.homeBean)
        val source = ownedNativeHomeEditor(native, language, media, accounts)
        editor = source
        try {
            launch { native.state.collect { state ->
                flow.setDismissAllowed(destination, state.status.dismissAllowed)
                output.value = IosCheckInFlowState(editor = source, dismissAllowed = state.status.dismissAllowed)
            } }
            launch { native.events.collect { event ->
                if (flow.canAccess() && native.isCurrent()) when (event.kind) {
                    "close" -> flow.cancel(destination)
                    "saved" -> event.preparationId?.let { flow.saved(destination, it) }
                }
            } }
            awaitCancellation()
        } finally {
            source.revoke()
            if (editor === source) editor = null
            coroutineContext.cancelChildren()
        }
    }
}

data class IosCheckInFlowState(val editor: IosHomeCheckInEditor? = null,
    val dismissAllowed: Boolean = true, val finished: Boolean = false)
