package com.coffeepeek.feature.discovery.impl.editorial

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Native Discovery expands the shared catalog without changing its search or navigation stack. */
class NativeEditorialCollectionsIosDisclosure(private val createCatalog: () -> NativeEditorialCollectionsSession) {
    private val mutableExpanded = MutableStateFlow(false)
    private var catalog: NativeEditorialCollectionsSession? = null
    val expanded = mutableExpanded.asStateFlow()
    fun open(citySlug: String?, locale: String, prepare: (NativeEditorialCollectionsSession) -> Unit) {
        if (mutableExpanded.value) return
        val session = catalog ?: createCatalog().also { catalog = it }
        session.context(citySlug, locale, false)
        prepare(session)
        mutableExpanded.value = true
    }
    fun collapse() {
        mutableExpanded.value = false
        val session = catalog ?: return
        val state = session.current()
        session.context(state.citySlug, state.locale, false)
    }
}
