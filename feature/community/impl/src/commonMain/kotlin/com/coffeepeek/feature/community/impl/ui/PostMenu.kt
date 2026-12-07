package com.coffeepeek.feature.community.impl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuAction
import com.coffeepeek.core.designsystem.component.CoffeePeekMenuIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekPlainIconButton
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.community.impl.resources.*
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Only actions available to this viewer; destructive actions remain explicit. */
@Composable
internal fun PostMenu(actions: PostCardActions, enabled: Boolean, hiding: Boolean) {
    if (actions.onShare == null && actions.onBlock == null && actions.onEdit == null && actions.onHide == null && actions.onReport == null && actions.onDelete == null) return
    val label = stringResource(Res.string.community_actions)
    val items = postMenuItems(actions, hiding)
    var open by remember { mutableStateOf(false) }
    CoffeePeekPlainIconButton(onClick = { open = true }, enabled = enabled) {
        CoffeePeekIcon(CoffeePeekIcons.MoreHorizontal, label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) PostMenuSheet(items, enabled, { open = false }, select = { action -> open = false; action() })
}

@Composable
internal fun PostMenuSheet(items: List<CoffeePeekMenuAction>, enabled: Boolean, dismiss: () -> Unit,
    message: String = "", select: (() -> Unit) -> Unit = { it() }) {
    com.coffeepeek.core.designsystem.component.CoffeePeekActionSheet(
        stringResource(Res.string.community_actions), message,
        items.map { item -> com.coffeepeek.core.designsystem.component.CoffeePeekDialogAction(
            item.label, { select(item.onClick) }, enabled = enabled, destructive = item.destructive) },
        dismiss, stringResource(Res.string.community_cancel),
    )
}

@Composable
internal fun postMenuItems(actions: PostCardActions, hiding: Boolean): List<CoffeePeekMenuAction> = buildList {
        actions.onShare?.let { add(CoffeePeekMenuAction(stringResource(Res.string.community_share), CoffeePeekIcons.Share, nativeIcon = CoffeePeekMenuIcon.Share, onClick = it)) }
        actions.onEdit?.let { add(CoffeePeekMenuAction(stringResource(Res.string.community_edit), CoffeePeekIcons.Edit, nativeIcon = CoffeePeekMenuIcon.Edit, onClick = it)) }
        actions.onHide?.let {
            // The menu has no disabled rows: while the hide request is running the row only says so and does nothing.
            add(CoffeePeekMenuAction(stringResource(if (hiding) Res.string.community_saving else Res.string.community_hide), CoffeePeekIcons.VisibilityOff, nativeIcon = CoffeePeekMenuIcon.Hide, onClick = if (hiding) ({}) else it))
        }
        actions.onReport?.let { add(CoffeePeekMenuAction(stringResource(Res.string.community_report), CoffeePeekIcons.Error, nativeIcon = CoffeePeekMenuIcon.Report, onClick = it)) }
        actions.onDelete?.let { add(CoffeePeekMenuAction(stringResource(Res.string.community_delete), CoffeePeekIcons.Delete, destructive = true, onClick = it)) }
        actions.onBlock?.let { add(CoffeePeekMenuAction(stringResource(Res.string.community_block_author), CoffeePeekIcons.VisibilityOff, destructive = true, nativeIcon = CoffeePeekMenuIcon.Block, onClick = it)) }
}

@Composable
private fun PostMenuPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    Surface {
        PostMenu(PostCardActions(null, null, null, null, {}, onShare = {}, onEdit = {}, onHide = {}, onDelete = {}), true, false)
    }
}
@Preview @Composable private fun PostMenuLightPreview() = PostMenuPreview(false)
@Preview @Composable private fun PostMenuDarkPreview() = PostMenuPreview(true)
