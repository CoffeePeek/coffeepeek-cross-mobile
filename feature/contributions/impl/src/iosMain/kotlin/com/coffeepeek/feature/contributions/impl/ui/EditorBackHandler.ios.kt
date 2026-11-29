@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.coffeepeek.feature.contributions.impl.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.backhandler.BackHandler

@Composable
internal actual fun EditorBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
