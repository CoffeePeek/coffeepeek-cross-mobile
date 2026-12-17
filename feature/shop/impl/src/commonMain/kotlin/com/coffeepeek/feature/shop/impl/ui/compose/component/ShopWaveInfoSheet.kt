package com.coffeepeek.feature.shop.impl.ui.compose.component


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_wave_dismiss
import com.coffeepeek.feature.shop.impl.resources.shop_wave_selected
import com.coffeepeek.feature.shop.impl.resources.shop_wave_title
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopWave
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.feature.shop.impl.ui.data.LocalShopAnalytics

@Composable
internal fun ShopWaveInfoSheet(level: ShopWave, onDismiss: () -> Unit) {
    LocalShopAnalytics.current.Overlay {
        CoffeePeekSwipeDismissModalBottomSheet(onDismiss, stringResource(Res.string.shop_wave_dismiss)) {
            ShopWaveInfoContent(level)
        }
    }
}

@Composable
private fun ShopWaveInfoContent(selectedLevel: ShopWave) {
    val selectedDescription = stringResource(Res.string.shop_wave_selected)
    Column(Modifier.fillMaxWidth().padding(horizontal = CoffeePeekDimens.spacing4)
        .padding(bottom = CoffeePeekDimens.spacing6), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        Text(stringResource(Res.string.shop_wave_title), style = MaterialTheme.typography.titleLarge)
        ShopWave.entries.forEach { level ->
            val selected = selectedLevel == level
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .semantics(mergeDescendants = true) { if (selected) stateDescription = selectedDescription }
                .padding(CoffeePeekDimens.spacing3), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
                Text(level.numeral, Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(level.hint), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (selected) CoffeePeekIcon(CoffeePeekIcons.Check, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// Preview content avoids requiring an interactive modal window in the IDE.
@Preview @Composable private fun ShopWaveInfoSheetLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShopWaveInfoContent(ShopWave.Second)
}

@Preview @Composable private fun ShopWaveInfoSheetDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShopWaveInfoContent(ShopWave.Second)
}
