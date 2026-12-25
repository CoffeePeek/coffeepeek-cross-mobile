package com.coffeepeek.admin.ui.screen.checkins

import androidx.compose.runtime.Composable

/** The home side of the global check-in; the feature owns Home form state. [Content] dismisses after a save too. */
interface CheckInCreateFlowRenderer {
    @Composable
    fun Content(onDismiss: () -> Unit, onSaved: () -> Unit)
}
