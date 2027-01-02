package com.coffeepeek.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * Flame plus day count. [label] (for example "3 days in a row") turns it into a tinted chip;
 * without it the badge is the compact inline form used beside names and in stats.
 */
@Composable
fun CoffeePeekStreakBadge(days: Int, description: String, modifier: Modifier = Modifier, label: String? = null) {
    val accent = MaterialTheme.colorScheme.coffeePeekSecondaryAccent
    val chip = label != null
    Row(modifier.then(if (chip) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp) else Modifier)
        .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        CoffeePeekIcon(CoffeePeekIcons.Fire, null, Modifier.size(if (chip) 16.dp else 14.dp), tint = accent)
        Text(label ?: days.toString(), color = accent, fontWeight = FontWeight.SemiBold,
            style = if (chip) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun CoffeePeekStreakPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CoffeePeekStreakBadge(3, "3 days in a row", label = "3 days in a row")
            CoffeePeekStreakBadge(12, "12 days in a row")
        }
    }
}

@Preview @Composable private fun CoffeePeekStreakLightPreview() = CoffeePeekStreakPreview(false)
@Preview @Composable private fun CoffeePeekStreakDarkPreview() = CoffeePeekStreakPreview(true)
