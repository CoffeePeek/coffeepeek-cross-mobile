package com.coffeepeek.feature.discovery.impl.editorial

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun EditorialCollectionCard(
    item: EditorialCollectionSummary, onOpen: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    aspectRatio: Float? = null,
) {
    CoffeePeekCollectionCard(item.title, editorialCollectionSubtitle(item), modifier,
        onClick = onOpen, enabled = enabled, aspectRatio = aspectRatio,
        image = { EditorialCover(item.thumbnailUrl ?: item.coverUrl, it) })
}

@Composable
internal fun EditorialCover(url: String?, modifier: Modifier = Modifier) {
    if (url != null) CoffeePeekBrandedImage(url, modifier)
    else CoffeePeekImagePlaceholder(modifier)
}

@Composable
internal fun editorialCollectionSubtitle(item: EditorialCollectionSummary): String =
    stringResource(Res.string.discovery_editorial_location_count, editorialGeography(item),
        stringResource(Res.string.discovery_editorial_count, item.visibleShopCount))

@Composable
internal fun editorialGeography(item: EditorialCollectionSummary): String =
    item.cityName?.takeIf { item.scope == EditorialCollectionScope.City && it.isNotBlank() }
        ?: stringResource(Res.string.discovery_editorial_global)

internal fun editorialPreviewSummary(title: String = "Filter coffee and a slow breakfast in your favorite city", slug: String = "filter") =
    EditorialCollectionSummary(slug, slug, "/picks/$slug", title, "revision", visibleShopCount = 6)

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
