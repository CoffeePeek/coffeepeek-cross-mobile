package com.coffeepeek.admin.ui.screen.checkins

import androidx.compose.runtime.Composable

/** The global creation menu and Home form. [onShop] gets a chosen coffee shop, or null for the full choice. */
interface CheckInCreateFlowRenderer {
    @Composable
    fun Content(onDismiss: () -> Unit, onShop: (slug: String?) -> Unit, onHomeSaved: () -> Unit, firstCheckIn: Boolean)
}
