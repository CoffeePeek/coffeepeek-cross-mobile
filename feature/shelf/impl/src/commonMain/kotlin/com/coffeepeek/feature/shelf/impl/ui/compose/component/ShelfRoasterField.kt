package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.compose.previewToday
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShelfRoasterField(state: ShelfAddState, onAction: (ShelfAddAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CoffeePeekTextField(stringResource(Res.string.shelf_form_roaster), state.form.roaster,
            { onAction(ShelfAddAction.RoasterChanged(it)) }, stringResource(Res.string.shelf_form_roaster_hint))
        if (state.roasterSearching) CoffeePeekLoader(size = 20.dp)
        if (state.roasterSearchFailed) Text(stringResource(Res.string.shelf_form_coffee_failed), color = MaterialTheme.colorScheme.error)
        if (state.roasterOptions.isNotEmpty()) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(state.roasterOptions, key = { it }) { name ->
                Text(name, Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(CoffeePeekDimens.radiusMd))
                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable { onAction(ShelfAddAction.RoasterChosen(name)) }
                    .padding(horizontal = 12.dp, vertical = 16.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Preview @Composable private fun RoasterFieldLight() = CoffeePeekTheme(darkTheme = false) {
    ShelfRoasterField(ShelfAddState(previewToday, roasterOptions = listOf("River Roasters", "Roast")), {})
}
@Preview @Composable private fun RoasterFieldDark() = CoffeePeekTheme(darkTheme = true) {
    ShelfRoasterField(ShelfAddState(previewToday, roasterOptions = listOf("River Roasters", "Roast")), {})
}
