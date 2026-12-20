package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

@Composable
internal expect fun rememberCoffeePeekSpellingTransformation(
    value: String,
    enabled: Boolean,
    color: Color,
): VisualTransformation

@Composable
internal expect fun CoffeePeekSpellingInput(enabled: Boolean, content: @Composable () -> Unit)

internal class CoffeePeekSpellingTransformation(
    private val checkedText: String,
    private val typos: List<IntRange>,
    private val color: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.text != checkedText || typos.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val style = SpanStyle(color = color, textDecoration = TextDecoration.Underline)
        val marked = buildAnnotatedString {
            append(text)
            typos.forEach { range ->
                if (!range.isEmpty() && range.first >= 0 && range.last < text.length) {
                    addStyle(style, range.first, range.last + 1)
                }
            }
        }
        return TransformedText(marked, OffsetMapping.Identity)
    }
}
