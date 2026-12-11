package com.coffeepeek.feature.discovery.impl.ui

import com.coffeepeek.feature.discovery.impl.resources.Res
import com.coffeepeek.feature.discovery.impl.resources.discovery_section_roasters
import com.coffeepeek.feature.discovery.impl.resources.discovery_section_shops
import com.coffeepeek.feature.discovery.impl.resources.discovery_show_all
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton as TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.coffeePeekSecondaryAccent

@Composable
internal fun DiscoverySectionTitle(title: String, onShowAll: () -> Unit, modifier: Modifier = Modifier,
    actionLabel: String = stringResource(Res.string.discovery_show_all)) {
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            ShowAllAction(onShowAll, actionLabel, Modifier.align(Alignment.End))
        }
        return
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        ShowAllAction(onShowAll, actionLabel)
    }
}

@Composable
private fun ShowAllAction(onClick: () -> Unit, label: String, modifier: Modifier = Modifier) {
    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.coffeePeekSecondaryAccent)
    TextButton(onClick, modifier, colors = colors) {
        Text(label)
        CoffeePeekIcon(CoffeePeekIcons.ChevronRight, null, Modifier.padding(start = CoffeePeekDimens.spacing1).size(16.dp))
    }
}

@Composable
private fun DiscoverySectionTitlePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Column {
        DiscoverySectionTitle(stringResource(Res.string.discovery_section_shops), {})
        DiscoverySectionTitle(stringResource(Res.string.discovery_section_roasters), {})
    }
}

@Preview @Composable private fun DiscoverySectionTitlePreviewLight() = DiscoverySectionTitlePreview(false)
@Preview @Composable private fun DiscoverySectionTitlePreviewDark() = DiscoverySectionTitlePreview(true)
@Preview
@Composable
private fun DiscoverySectionTitleLargePreview() = CoffeePeekTheme {
    CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(LocalDensity.current.density, 2f)) {
        DiscoverySectionTitle(stringResource(Res.string.discovery_section_roasters), {}, Modifier.width(320.dp))
    }
}
