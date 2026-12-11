package com.coffeepeek.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import org.jetbrains.compose.ui.tooling.preview.Preview

/** The ordinary anchored menu, whose actions are read only after the user opens it. */
@Composable
fun CoffeePeekDeferredActionMenu(
    actions: List<CoffeePeekMenuAction>?, loading: CoffeePeekMenuAction, onRequest: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable (open: () -> Unit) -> Unit,
) {
    if (CoffeePeekNativeDeferredMenu(actions, onRequest, modifier, enabled, content)) return
    CoffeePeekActionMenu(actions ?: listOf(loading), modifier, enabled) { open ->
        content { onRequest(); open() }
    }
}

@Composable
internal expect fun CoffeePeekNativeDeferredMenu(
    actions: List<CoffeePeekMenuAction>?, onRequest: () -> Unit, modifier: Modifier, enabled: Boolean,
    content: @Composable (open: () -> Unit) -> Unit,
): Boolean

@Composable private fun DeferredActionMenuPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    CoffeePeekDeferredActionMenu(listOf(CoffeePeekMenuAction("Поделиться", CoffeePeekIcons.Share) {}),
        CoffeePeekMenuAction("Загрузка", null) {}, {}) { open ->
        CoffeePeekPlainIconButton(open) { CoffeePeekIcon(CoffeePeekIcons.MoreHorizontal, "Действия") }
    }
}
@Preview @Composable private fun DeferredActionMenuLightPreview() = DeferredActionMenuPreview(false)
@Preview @Composable private fun DeferredActionMenuDarkPreview() = DeferredActionMenuPreview(true)
