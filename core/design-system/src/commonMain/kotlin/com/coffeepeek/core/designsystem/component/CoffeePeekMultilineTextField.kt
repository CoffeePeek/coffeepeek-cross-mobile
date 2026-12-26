package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun CoffeePeekMultilineTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    maxLength: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorDescription: String? = null,
    spellCheck: Boolean = false,
) {
    val fieldModifier = modifier.fillMaxWidth().heightIn(min = 80.dp)
    if (CoffeePeekNativeMultilineTextField(value, onValueChange, label, placeholder, maxLength,
            fieldModifier, enabled, errorDescription)) return
    val spelling = rememberCoffeePeekSpellingHighlights(value, spellCheck && enabled)
    CoffeePeekSpellingInput(spellCheck) {
        CoffeePeekMultilineTextFieldContent(value, onValueChange, label, placeholder, maxLength, fieldModifier,
            enabled, errorDescription, spellCheck, spelling)
    }
}

@Composable
private fun CoffeePeekMultilineTextFieldContent(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    maxLength: Int,
    modifier: Modifier,
    enabled: Boolean,
    errorDescription: String?,
    spellCheck: Boolean,
    spelling: CoffeePeekSpellingHighlights?,
) {
    val colors = MaterialTheme.colorScheme
    val container = colors.onSurface.copy(alpha = 0.04f)
    val underline = remember { CoffeePeekSpellingUnderline() }
    CoffeePeekCompactOutlinedTextField(
        value, { onValueChange(it.take(maxLength)) },
        modifier = modifier.semantics { contentDescription = label },
        enabled = enabled, singleLine = false,
        isError = errorDescription != null, errorDescription = errorDescription,
        onTextLayout = underline::updateLayout,
        textContentModifier = if (spellCheck) underline.modifier(spelling, colors.error) else null,
        keyboardOptions = if (spellCheck) KeyboardOptions(autoCorrectEnabled = false) else KeyboardOptions.Default,
        shape = RoundedCornerShape(CoffeePeekDimens.buttonRadius),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(placeholder, color = colors.onSurfaceVariant) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            disabledContainerColor = container,
            errorContainerColor = container,
            focusedBorderColor = colors.outline,
        ),
    )
}

@Composable
internal expect fun CoffeePeekNativeMultilineTextField(
    value: String, onValueChange: (String) -> Unit, label: String, placeholder: String,
    maxLength: Int, modifier: Modifier, enabled: Boolean, errorDescription: String?,
): Boolean

@Composable
private fun CoffeePeekMultilineTextFieldPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val sample = "Loved the fitler."
    val spelling = CoffeePeekSpellingHighlights(sample, listOf(10 until 16))
    CoffeePeekMultilineTextFieldContent(sample, {}, "Description", "What did you like?", 1000,
        Modifier.fillMaxWidth().heightIn(min = 80.dp), true, null, true, spelling)
}

@Preview @Composable private fun CoffeePeekMultilineTextFieldLightPreview() = CoffeePeekMultilineTextFieldPreview(false)
@Preview @Composable private fun CoffeePeekMultilineTextFieldDarkPreview() = CoffeePeekMultilineTextFieldPreview(true)
