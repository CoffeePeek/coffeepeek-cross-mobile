package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Public editorial reading surfaces; the application owns destinations and sharing. */
interface EditorialCollectionsEntry {
    @Composable
    fun DiscoverySection(
        citySlug: String?, active: Boolean,
        onOpenCatalog: (String?) -> Unit, onOpenCollection: (String) -> Unit,
        modifier: Modifier = Modifier,
    )

    @Composable
    fun Catalog(
        citySlug: String?, onBack: () -> Unit, onOpenCollection: (String) -> Unit, modifier: Modifier,
        active: Boolean = true, bottomClearance: Dp = 0.dp,
    )

    @Composable
    fun Detail(
        slug: String, onBack: () -> Unit, onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit, onShare: (String) -> Unit, modifier: Modifier,
    )
}
