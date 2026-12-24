package com.coffeepeek.feature.collections.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekImagePlaceholder
import com.coffeepeek.core.designsystem.component.CoffeePeekRowSeparator
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.collections.domain.model.SavedCollectionSummary
import com.coffeepeek.feature.collections.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

/** One line of the grouped library: the first and last rows round the corners of their section. */
@Composable
internal fun SavedCollectionRow(value: SavedCollectionSummary, first: Boolean, last: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, image: @Composable (Modifier) -> Unit = { CoffeePeekImagePlaceholder(it) }) {
    val top = if (first) CoffeePeekDimens.radiusLg else 0.dp
    val bottom = if (last) CoffeePeekDimens.radiusLg else 0.dp
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            image(Modifier.size(56.dp).clip(RoundedCornerShape(CoffeePeekDimens.radiusMd)))
            SavedCollectionRowLabels(value, Modifier.weight(1f))
            CoffeePeekIcon(CoffeePeekIcons.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!last) CoffeePeekRowSeparator(Modifier.padding(start = 84.dp))
    }
}

@Composable
private fun SavedCollectionRowLabels(value: SavedCollectionSummary, modifier: Modifier) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (value.description.isNotBlank()) Text(value.description, style = MaterialTheme.typography.bodySmall, color = secondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(stringResource(Res.string.collections_saved_count, value.itemCount), style = MaterialTheme.typography.bodySmall, color = secondary)
    }
}

@Composable private fun SavedCollectionRowSample(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column(Modifier.width(360.dp)) {
        SavedCollectionRow(SavedCollectionSummary("one", "Weekend coffee shops", "For a slow morning", itemCount = 7), true, false, {})
        SavedCollectionRow(SavedCollectionSummary("two", "Favorites", itemCount = 3), false, true, {})
    }
}
@Preview @Composable private fun SavedCollectionRowLightPreview() = SavedCollectionRowSample(false)
@Preview @Composable private fun SavedCollectionRowDarkPreview() = SavedCollectionRowSample(true)
