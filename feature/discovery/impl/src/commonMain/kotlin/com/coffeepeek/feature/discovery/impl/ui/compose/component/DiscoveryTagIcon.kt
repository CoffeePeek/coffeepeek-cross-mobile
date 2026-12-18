package com.coffeepeek.feature.discovery.impl.ui.compose.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekShopTagIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun DiscoveryTagIcon(slug: String) {
    CoffeePeekIcon(CoffeePeekShopTagIcons.forSlug(slug), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Preview @Composable private fun DiscoveryTagIconLightPreview() = CoffeePeekTheme(darkTheme = false) { DiscoveryTagIcon("pet_friendly") }
@Preview @Composable private fun DiscoveryTagIconDarkPreview() = CoffeePeekTheme(darkTheme = true) { DiscoveryTagIcon("decaf") }
