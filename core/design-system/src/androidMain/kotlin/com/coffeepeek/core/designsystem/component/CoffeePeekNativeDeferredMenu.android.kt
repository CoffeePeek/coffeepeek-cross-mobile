package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun CoffeePeekNativeDeferredMenu(
    actions: List<CoffeePeekMenuAction>?, onRequest: () -> Unit, modifier: Modifier, enabled: Boolean,
    content: @Composable (open: () -> Unit) -> Unit,
): Boolean = false
