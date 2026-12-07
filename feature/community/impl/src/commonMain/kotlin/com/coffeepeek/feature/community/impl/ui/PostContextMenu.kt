package com.coffeepeek.feature.community.impl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.core.designsystem.component.*
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.authorblocking.api.AuthorBlockActions
import com.coffeepeek.feature.community.api.CommunityHost
import com.coffeepeek.feature.community.impl.post.*
import com.coffeepeek.feature.community.impl.resources.*
import com.coffeepeek.feature.community.impl.timeline.MessageKind
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Profile menus resolve the canonical post permissions only after an explicit tap. */
@Composable
internal fun PostContextMenu(id: String, host: CommunityHost, blocks: AuthorBlockActions,
    onEditHome: (String) -> Unit, onSignIn: () -> Unit, onChanged: () -> Unit, initiallyOpen: Boolean, createModel: () -> PostViewModel) {
    var open by remember(id) { mutableStateOf(initiallyOpen) }
    CoffeePeekPlainIconButton({ open = true }) {
        CoffeePeekIcon(CoffeePeekIcons.MoreHorizontal, stringResource(Res.string.community_actions),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) PostContextOwner(id, createModel) { model ->
        PostContextSession(model, host, blocks, onEditHome, onSignIn, onChanged) { open = false }
    }
}

@Composable
private fun PostContextOwner(id: String, createModel: () -> PostViewModel, content: @Composable (PostViewModel) -> Unit) {
    val owner = remember(id) { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
        content(viewModel(key = "history-post-menu:$id", initializer = { createModel() }))
    }
}

@Composable
private fun PostContextSession(vm: PostViewModel, host: CommunityHost, blocks: AuthorBlockActions,
    onEditHome: (String) -> Unit, onSignIn: () -> Unit, onChanged: () -> Unit, dismiss: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var feedback by remember { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(true) }
    var secondaryOpened by remember { mutableStateOf(false) }
    val secondary = state.editing != null || state.showDeleteConfirmation || state.isDeleting || state.isReportOpen
    LaunchedEffect(secondary) {
        if (secondary) secondaryOpened = true
        else if (secondaryOpened) {
            selecting = true
            secondaryOpened = false
        }
    }
    ObservePostContextEvents(vm, { feedback = it }, onSignIn, onChanged, dismiss)
    PostScreenSheets(state, vm::onAction)
    val actions = postContextActions(state, vm::onAction, host, blocks, onEditHome, dismiss)
    if (selecting && !secondary && feedback == null) {
        PostContextSelector(state, actions, dismiss, { vm.onAction(PostAction.Reload) }) { action ->
            selecting = false
            action()
        }
    }
    feedback?.let { message ->
        CoffeePeekActionDialog(stringResource(Res.string.community_error_title), message, emptyList(),
            stringResource(Res.string.community_close)) { feedback = null; selecting = true }
    }
}

@Composable
private fun ObservePostContextEvents(vm: PostViewModel, onMessage: (String) -> Unit,
    onSignIn: () -> Unit, onChanged: () -> Unit, dismiss: () -> Unit) {
    val texts by rememberUpdatedState(messageTexts())
    val changed by rememberUpdatedState(onChanged)
    val close by rememberUpdatedState(dismiss)
    val signIn by rememberUpdatedState(onSignIn)
    val message by rememberUpdatedState(onMessage)
    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                PostEvent.Deleted -> if (vm.state.value.isDeleted) {
                    changed()
                    close()
                }
                PostEvent.SignInRequested -> {
                    close()
                    signIn()
                }
                is PostEvent.Message -> if (event.message.kind == MessageKind.EditSaved) {
                    changed()
                    close()
                } else if (event.message.kind == MessageKind.ReportSent) close() else message(texts.text(event.message))
            }
        }
    }
}

@Composable
private fun postContextActions(state: PostState, send: (PostAction) -> Unit, host: CommunityHost,
    blocks: AuthorBlockActions, editHome: (String) -> Unit, dismiss: () -> Unit): PostCardActions? {
    if (state.isLoggedIn == true && state.ownAuthorSlug == null) return null
    val post = state.post ?: return null
    val callbacks = PostCallbacks(dismiss, {}, { _, _, _ -> }, {}, {}, {
        dismiss()
        editHome(it)
    })
    val sharer = postSharer(host, listOf(post), state.isLoggedIn, onClosed = dismiss)
    val contextBlocks = object : AuthorBlockActions {
        override fun requestBlock(author: com.coffeepeek.feature.authorblocking.api.AuthorReference) {
            dismiss()
            blocks.requestBlock(author)
        }
        override fun requestUnblock(author: com.coffeepeek.feature.authorblocking.api.AuthorReference) = blocks.requestUnblock(author)
    }
    return postActions(post, state, send, callbacks, contextBlocks, stringResource(Res.string.community_author), sharer) {}
}

@Composable
private fun PostContextSelector(state: PostState, actions: PostCardActions?, dismiss: () -> Unit, retry: () -> Unit, select: (() -> Unit) -> Unit = { it() }) {
    if (actions != null) {
        PostMenuSheet(postMenuItems(actions, state.isChangingVisibility), !state.isMutating, dismiss, select = select)
        return
    }
    val items = listOf(CoffeePeekDialogAction(stringResource(Res.string.community_retry), retry, enabled = !state.isLoading))
    val message = when {
        state.isLoading || state.isLoggedIn == null -> stringResource(Res.string.community_loading)
        actions == null -> stringResource(Res.string.community_post_unavailable_body)
        else -> ""
    }
    CoffeePeekActionSheet(stringResource(Res.string.community_actions), message, items,
        dismiss, stringResource(Res.string.community_cancel))
}

@Composable private fun PostContextPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    PostContextSelector(PostState(isLoggedIn = true, post = previewPost()),
        PostCardActions(null, null, null, null, {}, onEdit = {}, onDelete = {}, onShare = {}), {}, {})
}
@Preview @Composable private fun PostContextLightPreview() = PostContextPreview(false)
@Preview @Composable private fun PostContextDarkPreview() = PostContextPreview(true)
