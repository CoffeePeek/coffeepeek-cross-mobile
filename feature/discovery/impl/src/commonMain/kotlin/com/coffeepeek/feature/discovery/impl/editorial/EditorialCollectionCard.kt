package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCollectionCard(
    item: EditorialCollectionSummary, onOpen: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    val geography = editorialGeography(item)
    val description = stringResource(Res.string.discovery_editorial_card_description, item.title, item.visibleShopCount, geography)
    CoffeePeekCard(modifier, onClick = onOpen, enabled = enabled, border = coffeePeekCardBorder(),
        contentPadding = PaddingValues(CoffeePeekDimens.spacing3),
        header = { EditorialCover(item.thumbnailUrl ?: item.coverUrl) }) {
        Column(Modifier.clearAndSetSemantics { contentDescription = description },
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(Res.string.discovery_editorial_count, item.visibleShopCount),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(geography, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun EditorialCover(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().aspectRatio(1.5f).clearAndSetSemantics {}) {
        if (url != null) CoffeePeekBrandedImage(url, Modifier.fillMaxSize())
        else CoffeePeekImagePlaceholder(Modifier.fillMaxSize())
    }
}

@Composable
internal fun editorialGeography(item: EditorialCollectionSummary): String =
    item.cityName?.takeIf { item.scope == EditorialCollectionScope.City && it.isNotBlank() }
        ?: stringResource(Res.string.discovery_editorial_global)

internal fun editorialPreviewSummary(title: String = "За фильтром и неспешным завтраком в любимом городе") =
    EditorialCollectionSummary("filter", "filter", "/collections/filter", title, "revision", visibleShopCount = 6)

@Composable
private fun EditorialCardPreview(dark: Boolean, fontScale: Float = 1f) = CoffeePeekTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        Box(Modifier.width(320.dp).padding(16.dp)) { EditorialCollectionCard(editorialPreviewSummary(), {}) }
    }
}

@Preview @Composable private fun EditorialCardLightPreview() = EditorialCardPreview(false)
@Preview @Composable private fun EditorialCardDarkPreview() = EditorialCardPreview(true)
@Preview @Composable private fun EditorialCardLargeLightPreview() = EditorialCardPreview(false, 2f)
@Preview @Composable private fun EditorialCardLargeDarkPreview() = EditorialCardPreview(true, 2f)
