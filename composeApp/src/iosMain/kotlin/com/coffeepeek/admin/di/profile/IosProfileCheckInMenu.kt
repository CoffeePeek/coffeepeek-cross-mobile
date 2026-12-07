package com.coffeepeek.admin.di.profile

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import com.coffeepeek.admin.AppContent
import com.coffeepeek.admin.ui.screen.community.CheckInDetailScreenRenderer
import org.koin.compose.koinInject

/** Native history borrows the same lazy, feature-owned actions as the Compose profile. */
@OptIn(ExperimentalComposeUiApi::class)
internal fun profileCheckInMenuController(id: String, allowed: () -> Boolean, changed: () -> Unit) =
    ComposeUIViewController(configure = { opaque = false }) {
        AppContent {
            if (allowed()) koinInject<CheckInDetailScreenRenderer>().Menu(id, changed, false)
        }
    }
