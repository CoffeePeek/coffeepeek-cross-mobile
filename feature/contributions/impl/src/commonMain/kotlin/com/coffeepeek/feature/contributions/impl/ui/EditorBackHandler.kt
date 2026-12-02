package com.coffeepeek.feature.contributions.impl.ui

import androidx.compose.runtime.Composable

/** Intercepts the system back press; on platforms without one it is a no-op. */
@Composable
internal expect fun EditorBackHandler(enabled: Boolean, onBack: () -> Unit)
