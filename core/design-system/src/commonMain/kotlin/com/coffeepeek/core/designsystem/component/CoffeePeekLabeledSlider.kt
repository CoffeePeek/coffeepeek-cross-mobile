package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The first stop clears the selection. The caller supplies localized labels. */
@Composable
fun CoffeePeekLabeledSlider(title: String, value: String, selected: Int, stops: List<String>, onSelect: (Int) -> Unit) {
    CoffeePeekGroupSection(title = title, trailing = value) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            val inset = (maxWidth / (stops.size * 2) - 14.dp).coerceAtLeast(0.dp)
            Column {
                CoffeePeekDiscreteSlider(selected, stops.lastIndex, onSelect, title, value,
                    Modifier.fillMaxWidth().padding(horizontal = inset))
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                    stops.forEachIndexed { index, label ->
                        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Preview @Composable private fun LabeledSliderLightPreview() = CoffeePeekTheme(darkTheme = false) {
    CoffeePeekLabeledSlider("Кофейная волна", "Любая", 0, listOf("Любая", "1", "2", "3", "4")) {}
}

@Preview @Composable private fun LabeledSliderDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    CoffeePeekLabeledSlider("Кофейная волна", "4-я волна", 4, listOf("Любая", "1", "2", "3", "4")) {}
}
