package com.coffeepeek.admin.ui.screen.checkins

import androidx.compose.runtime.Composable
import org.koin.compose.koinInject

/** The home check-in form above the shop picker. */
@Composable
internal fun CheckInCreateFlow(onDismiss: () -> Unit, onSaved: () -> Unit, renderer: CheckInCreateFlowRenderer = koinInject()) {
    renderer.Content(onDismiss, onSaved)
}
