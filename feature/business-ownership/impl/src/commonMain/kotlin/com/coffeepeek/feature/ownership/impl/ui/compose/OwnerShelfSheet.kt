package com.coffeepeek.feature.ownership.impl.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.ownership.domain.model.*
import com.coffeepeek.feature.ownership.impl.resources.*
import com.coffeepeek.feature.ownership.impl.ui.compose.model.*
import org.jetbrains.compose.ui.tooling.preview.Preview

private typealias ShelfSend = (ShelfCommand, String) -> Unit

@Composable
internal fun OwnerShelfSheet(state: OwnerShelfState, send: ShelfSend) {
    var pending by remember(state.shopId) { mutableStateOf<ShelfCommand?>(null) }
    val confirm: (ShelfCommand) -> Unit = { if (state.dirty) pending = it else send(it, "") }
    val back = stringResource(Res.string.ownership_back)
    CoffeePeekSwipeDismissModalBottomSheet({ confirm(ShelfCommand.Close) }, back,
        dismissEnabled = !state.busy && !state.dirty, maxSheetHeightFraction = 0.92f, expandToMaxHeight = true) {
        OwnerShelfContent(state, send, confirm)
        pending?.let { command ->
            CoffeePeekActionDialog(stringResource(Res.string.ownership_discard_title),
                stringResource(Res.string.ownership_shelf_discard),
                listOf(CoffeePeekDialogAction(stringResource(Res.string.ownership_discard), {
                    pending = null
                    send(command, "")
                }, destructive = true)), stringResource(Res.string.ownership_cancel), { pending = null })
        }
    }
}

@Composable
private fun OwnerShelfContent(state: OwnerShelfState, send: ShelfSend, confirm: (ShelfCommand) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.ownership_shelf_title), style = MaterialTheme.typography.titleLarge)
                Text(state.title, style = MaterialTheme.typography.bodyMedium)
            }
            CoffeePeekTextButton({ confirm(ShelfCommand.Close) }, enabled = !state.busy) {
                Text(stringResource(Res.string.ownership_back))
            }
        }
        if (state.loading || state.busy) CoffeePeekLoader(contentDescription = stringResource(Res.string.ownership_loading))
        if (state.saved) Text(stringResource(Res.string.ownership_shelf_saved))
        state.problem?.let { ShelfProblem(it, state.loaded, confirm) }
        if (!state.loaded) return@Column
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { ShelfSearch(state, send) }
            items(state.results, key = { "add:" + it.key }) { pack ->
                CoffeePeekOutlinedButton({ send(ShelfCommand.Add, pack.key) }, Modifier.fillMaxWidth(),
                    enabled = state.editable && state.items.size < ShopShelf.LIMIT) {
                    Text(stringResource(Res.string.ownership_shelf_add, pack.name, pack.weight))
                }
            }
            if (state.hasNext) item {
                CoffeePeekButton(stringResource(Res.string.ownership_shelf_more), { send(ShelfCommand.Next, "") },
                    enabled = state.editable && !state.searching)
            }
            if (state.items.isEmpty()) item { Text(stringResource(Res.string.ownership_shelf_empty)) }
            items(state.items, key = { "pack:" + it.key }) { ShelfRow(it, state.editable, send) }
        }
        CoffeePeekButton(stringResource(Res.string.ownership_shelf_save), { send(ShelfCommand.Save, "") },
            enabled = state.editable && state.dirty)
    }
}

@Composable
private fun ShelfProblem(issue: OwnershipProblem, loaded: Boolean, confirm: (ShelfCommand) -> Unit) {
    val message = when (issue) {
        OwnershipProblem.Conflict -> Res.string.ownership_shelf_conflict
        OwnershipProblem.Validation -> Res.string.ownership_shelf_validation
        OwnershipProblem.NotFound -> Res.string.ownership_error_notfound
        OwnershipProblem.SignedOut -> Res.string.ownership_error_signedout
        else -> Res.string.ownership_error_unavailable
    }
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
    if (issue == OwnershipProblem.Conflict || (!loaded && issue == OwnershipProblem.Unavailable)) {
        CoffeePeekButton(stringResource(if (loaded) Res.string.ownership_shelf_reload else Res.string.ownership_retry),
            { confirm(ShelfCommand.Reload) })
    }
}

@Composable
private fun ShelfSearch(state: OwnerShelfState, send: ShelfSend) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val label = stringResource(Res.string.ownership_shelf_query)
        CoffeePeekTextField(label, state.query, { send(ShelfCommand.Query, it) }, label, enabled = state.editable)
        CoffeePeekOutlinedButton({ send(ShelfCommand.Search, "") }, Modifier.fillMaxWidth(),
            enabled = state.editable && !state.searching) {
            Text(stringResource(if (state.searching) Res.string.ownership_loading else Res.string.ownership_shelf_search))
        }
        when {
            state.items.size >= ShopShelf.LIMIT -> Text(stringResource(Res.string.ownership_shelf_limit))
            state.searchFailed -> Text(stringResource(Res.string.ownership_error_unavailable))
            state.searched && state.results.isEmpty() && !state.searching -> Text(stringResource(Res.string.ownership_shelf_none))
        }
    }
}

@Composable
private fun ShelfRow(pack: ShopPack, enabled: Boolean, send: ShelfSend) {
    CoffeePeekContentCard {
        val title = stringResource(Res.string.ownership_shelf_pack, pack.name, pack.weight)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val label = stringResource(Res.string.ownership_shelf_available)
            Text(label, Modifier.weight(1f))
            CoffeePeekSwitch(pack.available, { send(ShelfCommand.Toggle, pack.key) },
                Modifier.semantics { contentDescription = "$title, $label" }, enabled)
            CoffeePeekTextButton({ send(ShelfCommand.Remove, pack.key) }, enabled = enabled) {
                Text(stringResource(Res.string.ownership_shelf_remove))
            }
        }
    }
}

@Composable
private fun ShelfPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    val pack = ShopPack("coffee", "Kenya", 250, true)
    OwnerShelfContent(OwnerShelfState("id", "Why Knot?", ShopShelf(2, listOf(pack)),
        candidates = listOf(pack.copy(weight = 500))), { _, _ -> }, {})
}

@Preview @Composable private fun ShelfLightPreview() = ShelfPreview(false)
@Preview @Composable private fun ShelfDarkPreview() = ShelfPreview(true)
