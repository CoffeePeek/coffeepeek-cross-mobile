package com.coffeepeek.feature.community.impl.ui

import androidx.compose.runtime.Composable
import com.coffeepeek.core.designsystem.component.CoffeePeekActionDialog
import com.coffeepeek.core.designsystem.component.CoffeePeekDialogAction
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
internal fun PostDeleteConfirmation(onConfirm: () -> Unit, onCancel: () -> Unit) {
    CoffeePeekActionDialog(
        title = stringResource(Res.string.community_delete_question),
        message = stringResource(Res.string.community_delete_warning),
        actions = listOf(CoffeePeekDialogAction(stringResource(Res.string.community_delete), onConfirm, destructive = true)),
        cancelLabel = stringResource(Res.string.community_cancel),
        onDismiss = onCancel,
    )
}

@Composable
private fun PostDeleteConfirmationPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    PostDeleteConfirmation({}, {})
}

@Preview @Composable private fun PostDeleteConfirmationLightPreview() = PostDeleteConfirmationPreview(false)
@Preview @Composable private fun PostDeleteConfirmationDarkPreview() = PostDeleteConfirmationPreview(true)
