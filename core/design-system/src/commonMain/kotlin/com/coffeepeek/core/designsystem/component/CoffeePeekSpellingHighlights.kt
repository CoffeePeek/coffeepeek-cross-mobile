package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberCoffeePeekSpellingHighlights(value: String, enabled: Boolean): CoffeePeekSpellingHighlights?

@Composable
internal expect fun CoffeePeekSpellingInput(enabled: Boolean, content: @Composable () -> Unit)

internal class CoffeePeekSpellingHighlights(
    private val checkedText: String,
    private val typos: List<IntRange>,
) {
    fun rangesFor(text: String): List<IntRange> {
        if (text != checkedText) return emptyList()
        return typos.filter { !it.isEmpty() && it.first >= 0 && it.last < text.length }
    }
}
