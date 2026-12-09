package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekActionDialog
import com.coffeepeek.core.designsystem.component.CoffeePeekDialogAction
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.compose.previewToday
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun ShelfAddDialogs(state: ShelfAddState, onAction: (ShelfAddAction) -> Unit) {
    when {
        state.confirmDiscard -> CoffeePeekActionDialog(stringResource(Res.string.shelf_discard_title), stringResource(Res.string.shelf_discard_body),
            listOf(CoffeePeekDialogAction(stringResource(Res.string.shelf_discard_confirm), { onAction(ShelfAddAction.ConfirmClose) }, destructive = true)),
            stringResource(Res.string.shelf_cancel)) { onAction(ShelfAddAction.CancelClose) }
        state.confirmDuplicate -> CoffeePeekActionDialog(stringResource(Res.string.shelf_duplicate_title), stringResource(Res.string.shelf_duplicate_message),
            listOf(CoffeePeekDialogAction(stringResource(Res.string.shelf_duplicate_confirm), { onAction(ShelfAddAction.ConfirmDuplicate) })),
            stringResource(Res.string.shelf_cancel)) { onAction(ShelfAddAction.CancelDuplicate) }
    }
}

@Preview @Composable private fun ShelfDiscardLightPreview() = CoffeePeekTheme(darkTheme = false) {
    ShelfAddDialogs(ShelfAddState(previewToday, confirmDiscard = true), {})
}
@Preview @Composable private fun ShelfDiscardDarkPreview() = CoffeePeekTheme(darkTheme = true) {
    ShelfAddDialogs(ShelfAddState(previewToday, confirmDiscard = true), {})
}
