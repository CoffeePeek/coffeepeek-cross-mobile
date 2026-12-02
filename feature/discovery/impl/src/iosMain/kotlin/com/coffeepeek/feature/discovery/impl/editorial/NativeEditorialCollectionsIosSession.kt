package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.impl.ui.DiscoveryIosResources
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Resource preparation is cancellable and shares the same feature state as Android. */
class NativeEditorialCollectionsIosSession(val session: NativeEditorialCollectionsSession, languages: Flow<String>) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(EditorialIosPresentation(detailMode = session.current().placement == EditorialPlacement.Detail))
    val presentations = mutable.asStateFlow()
    init {
        scope.launch {
            combine(languages.distinctUntilChanged().map { DiscoveryIosResources() }, session.state) { resources, state -> resources to state }
                .collectLatest { (resources, state) ->
                    mutable.value = resources.editorialIosState(state)
                }
        }
    }
    fun close() {
        scope.cancel()
        session.close()
        mutable.value = EditorialIosPresentation(loading = false)
    }
}
