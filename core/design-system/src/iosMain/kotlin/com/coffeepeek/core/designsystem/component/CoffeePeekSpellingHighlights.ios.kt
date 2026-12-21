package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberCoffeePeekSpellingHighlights(
    value: String,
    enabled: Boolean,
): CoffeePeekSpellingHighlights? = null

@Composable
internal actual fun CoffeePeekSpellingInput(enabled: Boolean, content: @Composable () -> Unit) = content()
