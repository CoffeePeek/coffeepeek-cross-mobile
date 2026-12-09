package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.compose.previewToday
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShelfLabelSuggestions(state: ShelfAddState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.readingLabel) {
            CoffeePeekLoader(stringResource(Res.string.shelf_label_reading), size = 20.dp)
            Text(stringResource(Res.string.shelf_label_reading), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Preview @Composable private fun LabelLight() = CoffeePeekTheme(darkTheme = false) {
    ShelfLabelSuggestions(ShelfAddState(previewToday, readingLabel = true))
}
@Preview @Composable private fun LabelDark() = CoffeePeekTheme(darkTheme = true) {
    ShelfLabelSuggestions(ShelfAddState(previewToday, readingLabel = true))
}
