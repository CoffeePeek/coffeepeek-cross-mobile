package com.coffeepeek.feature.collections.impl.ui.compose

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import com.coffeepeek.core.designsystem.component.CoffeePeekDestructiveConfirmationSheet
import com.coffeepeek.feature.collections.api.*
import com.coffeepeek.feature.collections.domain.model.CollectionCoverInput
import com.coffeepeek.feature.collections.domain.repository.SavedCollectionsRepository
import com.coffeepeek.feature.collections.impl.ui.compose.component.SavedCollectionCoverImage
import com.coffeepeek.feature.collections.impl.ui.model.*
import com.coffeepeek.feature.collections.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun SavedEditorRuntime(state: SavedCollectionsState, action: (SavedCollectionsAction) -> Unit,
    saved: SavedCollectionsRepository, decode: CollectionPhotoDecoder, picker: CollectionCoverPicker, modifier: Modifier) {
    var picking by remember(state.accountVersion) { mutableStateOf(false) }
    var deleting by remember(state.accountVersion) { mutableStateOf(false) }
    var discarding by remember(state.accountVersion) { mutableStateOf(false) }
    val leave = { action(if (state.editing && !state.busy) SavedCollectionsAction.DiscardEdits else SavedCollectionsAction.Back) }
    val form = state.collection == null || state.editing
    val close = { if (form && !state.busy && state.hasUnsavedInput()) discarding = true else leave() }
    BackHandler { close() }
    val image: @Composable (Modifier) -> Unit = { m ->
        SavedCollectionCoverImage(state.collection?.summary?.let { if (state.removeCover) it.copy(cover = null) else it },
            state.coverInput, saved, decode, m)
    }
    if (form) SavedCollectionEditor(state, action, { picking = true }, { deleting = true }, modifier, close, image)
    else SavedCollectionDetail(state, action, { deleting = true }, modifier, image)
    key(state.accountVersion) {
        val version = state.accountVersion
        picker(picking, { picking = false }, { action(SavedCollectionsAction.CoverPreparing(it, version)) }, { picked ->
            action(SavedCollectionsAction.CoverPicked(CollectionCoverInput(picked.bytes, picked.mimeType, picked.fileName), version))
        })
    }
    if (deleting) SavedDeleteConfirmation({ deleting = false }) { action(SavedCollectionsAction.Delete) }
    if (discarding) SavedDiscardConfirmation({ discarding = false }, leave)
}

@Composable
private fun SavedDeleteConfirmation(dismiss: () -> Unit, confirm: () -> Unit) {
    CoffeePeekDestructiveConfirmationSheet(stringResource(Res.string.collections_delete_title),
        stringResource(Res.string.collections_delete_message), stringResource(Res.string.collections_delete_list),
        stringResource(Res.string.collections_cancel), { dismiss(); confirm() }, dismiss)
}

@Composable
private fun SavedDiscardConfirmation(dismiss: () -> Unit, confirm: () -> Unit) {
    CoffeePeekDestructiveConfirmationSheet(stringResource(Res.string.collections_discard_title),
        stringResource(Res.string.collections_discard_message), stringResource(Res.string.collections_discard_confirm),
        stringResource(Res.string.collections_keep_editing), { dismiss(); confirm() }, dismiss)
}
