package com.coffeepeek.feature.collections.impl.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.*
import com.coffeepeek.feature.collections.impl.ui.compose.component.SavedCollectionCard
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun SavedCollectionFeatured(value: SavedCollectionSummary?, open: (String) -> Unit, modifier: Modifier = Modifier,
    image: @Composable (Modifier) -> Unit = { CoffeePeekImagePlaceholder(it) }) {
    if (value == null || value.visibility != SavedCollectionVisibility.Public) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(value.title, style = MaterialTheme.typography.titleLarge)
        SavedCollectionCard(value, { open(value.id) }, Modifier.fillMaxWidth(), image)
    }
}

@Composable private fun SavedFeaturedSample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    SavedCollectionFeatured(SavedCollectionSummary("sample", "Кофейный маршрут", visibility = SavedCollectionVisibility.Public, itemCount = 5), {})
}
@Preview @Composable private fun SavedFeaturedLightPreview() = SavedFeaturedSample(false)
@Preview @Composable private fun SavedFeaturedDarkPreview() = SavedFeaturedSample(true)
