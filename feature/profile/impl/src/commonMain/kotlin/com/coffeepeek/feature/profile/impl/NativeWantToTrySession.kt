package com.coffeepeek.feature.profile.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.api.ProfileWantToTryShop
import com.coffeepeek.feature.profile.impl.ui.WantToTryViewModel
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryAction
import com.coffeepeek.feature.profile.impl.ui.model.WantToTryState
import kotlinx.coroutines.flow.map

/** [shops] is null until the server answers. */
data class NativeWantToTrySnapshot(val shops: List<ProfileWantToTryShop>?, val open: Boolean, val loading: Boolean,
    val removing: Set<String>, val removeFailed: Boolean)

/** Presentation adapter only: the caller owns the account check and the lifetime. */
class NativeWantToTrySession internal constructor(private val model: WantToTryViewModel, private val dispose: () -> Unit) {
    val state = model.state.map { it.snapshot() }
    fun current() = model.state.value.snapshot()
    fun open() = model.onAction(WantToTryAction.Open)
    fun closeList() = model.onAction(WantToTryAction.Close)
    fun retry() = model.onAction(WantToTryAction.Retry)
    fun remove(slug: String) = model.onAction(WantToTryAction.Remove(slug))
    fun close() = dispose()
}

fun createNativeWantToTrySession(port: ProfileWantToTryPort): NativeWantToTrySession {
    val model = WantToTryViewModel(port)
    val store = ViewModelStore().apply { put("want-to-try", model) }
    return NativeWantToTrySession(model, store::clear)
}

private fun WantToTryState.snapshot() = NativeWantToTrySnapshot(shops, isOpen, isLoading, removing, removeFailed)
