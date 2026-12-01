package com.coffeepeek.feature.discovery.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Public editorial reading surfaces; the application owns destinations and sharing. */
interface EditorialCollectionsEntry {
    @Composable
    fun DiscoverySection(
        citySlug: String?, active: Boolean, refreshing: Boolean,
        onOpenCatalog: (String?) -> Unit, onOpenCollection: (String) -> Unit,
        modifier: Modifier = Modifier,
        refreshRevision: Long = 0,
    )

    @Composable
    fun Catalog(citySlug: String?, onBack: () -> Unit, onOpenCollection: (String) -> Unit, modifier: Modifier)

    @Composable
    fun Detail(
        slug: String, onBack: () -> Unit, onOpenShop: (String) -> Unit,
        onSignIn: () -> Unit, onShare: (String) -> Unit, modifier: Modifier,
    )
}
