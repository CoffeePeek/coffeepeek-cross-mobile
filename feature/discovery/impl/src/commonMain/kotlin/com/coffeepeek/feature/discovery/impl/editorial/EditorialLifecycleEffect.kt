package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.coffeepeek.core.designsystem.resources.LocalCoffeePeekLanguageTag

/** A destination refreshes on foreground entry and cancels work when retained but hidden. */
@Composable
internal fun EditorialLifecycleEffect(
    model: EditorialViewModel, citySlug: String?, active: Boolean, preserveSelectedCity: Boolean = false,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val locale = LocalCoffeePeekLanguageTag.current
    DisposableEffect(model, lifecycle, citySlug, locale, active) {
        fun report() {
            val city = if (preserveSelectedCity) model.state.value.citySlug else citySlug
            model.onAction(EditorialAction.Context(city, locale, active && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)))
        }
        val observer = LifecycleEventObserver { _, _ -> report() }
        lifecycle.addObserver(observer)
        report()
        onDispose {
            lifecycle.removeObserver(observer)
            model.onAction(EditorialAction.Context(model.state.value.citySlug, locale, false))
        }
    }
}
