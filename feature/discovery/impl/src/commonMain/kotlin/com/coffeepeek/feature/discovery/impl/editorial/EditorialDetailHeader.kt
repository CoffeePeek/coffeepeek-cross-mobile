package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialDetailHeader(item: EditorialCollectionSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        EditorialCover(item.coverUrl)
        Column(Modifier.padding(horizontal = CoffeePeekDimens.spacing4),
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            Text(item.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(Res.string.discovery_editorial_from), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(editorialGeography(item), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(stringResource(Res.string.discovery_editorial_count, item.visibleShopCount),
                style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun EditorialDetailHeaderPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Box(Modifier.width(380.dp)) { EditorialDetailHeader(editorialPreviewSummary().copy(description = "Места для неспешного утра.")) }
}
@Preview @Composable private fun EditorialHeaderLightPreview() = EditorialDetailHeaderPreview(false)
@Preview @Composable private fun EditorialHeaderDarkPreview() = EditorialDetailHeaderPreview(true)
