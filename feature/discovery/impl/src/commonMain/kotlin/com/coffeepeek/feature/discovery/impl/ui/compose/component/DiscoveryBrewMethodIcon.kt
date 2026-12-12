package com.coffeepeek.feature.discovery.impl.ui.compose.component

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.icons.CoffeePeekBrewIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Discovery's catalog-name compatibility; shared artwork belongs to the design-system. */
internal fun discoveryBrewArtwork(name: String): DrawableResource =
    CoffeePeekBrewIcons.forCatalogName(name)

@Composable
internal fun DiscoveryBrewMethodIcon(name: String, size: Dp) {
    Icon(painterResource(discoveryBrewArtwork(name)), null, Modifier.size(size), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Preview @Composable private fun DiscoveryBrewMethodIconLightPreview() = CoffeePeekTheme(darkTheme = false) { DiscoveryBrewMethodIcon("V60", 22.dp) }
@Preview @Composable private fun DiscoveryBrewMethodIconDarkPreview() = CoffeePeekTheme(darkTheme = true) { DiscoveryBrewMethodIcon("Эспрессо", 22.dp) }
