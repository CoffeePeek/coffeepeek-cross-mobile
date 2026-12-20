package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.VisualTransformation

@Composable
internal actual fun rememberCoffeePeekSpellingTransformation(
    value: String,
    enabled: Boolean,
    color: Color,
): VisualTransformation = VisualTransformation.None

@Composable
internal actual fun CoffeePeekSpellingInput(enabled: Boolean, content: @Composable () -> Unit) = content()
