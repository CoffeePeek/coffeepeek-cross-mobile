package com.coffeepeek.feature.community.impl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

/** Keeps the existing anchored menu; the post and viewer permissions load on the first tap. */
@Composable
internal fun PostContextMenu(id: String, host: CommunityHost, blocks: AuthorBlockActions,
    onEditHome: (String) -> Unit, onSignIn: () -> Unit, onChanged: () -> Unit, initiallyOpen: Boolean, createModel: () -> PostViewModel) {
    val store = remember(id) { ViewModelStore() }
    var model by remember(id) { mutableStateOf<PostViewModel?>(null) }
    DisposableEffect(store) { onDispose { store.clear() } }
    val request = {
        val current = model
        if (current == null) model = createModel().also { store.put("profile-post-menu:$id", it) }
        else current.onAction(PostAction.Reload)
    }
    PostContextSession(model, host, blocks, onEditHome, onSignIn, onChanged, request)
}

@Composable
private fun PostContextSession(vm: PostViewModel?, host: CommunityHost, blocks: AuthorBlockActions,
    onEditHome: (String) -> Unit, onSignIn: () -> Unit, onChanged: () -> Unit, request: () -> Unit) {
    val state = vm?.state?.collectAsStateWithLifecycle()?.value ?: PostState(isLoading = true)
    var feedback by remember(vm) { mutableStateOf<String?>(null) }
    if (vm != null) {
        ObservePostContextEvents(vm, { feedback = it }, onSignIn, onChanged) {}
        PostScreenSheets(state, vm::onAction)
    }
    val send: (PostAction) -> Unit = { vm?.onAction(it) }
    val actions = postContextActions(state, send, host, blocks, onEditHome) {}
    PostContextControl(state, actions, request) { send(PostAction.Reload) }
    feedback?.let { message ->
        CoffeePeekActionDialog(stringResource(Res.string.community_error_title), message, emptyList(),
            stringResource(Res.string.community_close)) { feedback = null }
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
private fun PostContextControl(state: PostState, actions: PostCardActions?, request: () -> Unit, retry: () -> Unit) {
    val loading = state.isLoading || state.isLoadingAuthor || state.isLoggedIn == null
    val items = if (loading) null else actions?.let { postMenuItems(it, state.isChangingVisibility) }
        ?: listOf(CoffeePeekMenuAction(stringResource(Res.string.community_retry), CoffeePeekIcons.Retry, onClick = retry))
    val label = stringResource(Res.string.community_actions)
    CoffeePeekDeferredActionMenu(items,
        CoffeePeekMenuAction(stringResource(Res.string.community_loading), null, onClick = {}),
        request, enabled = !state.isMutating) { open ->
        CoffeePeekPlainIconButton(open, enabled = !state.isMutating) {
            CoffeePeekIcon(CoffeePeekIcons.MoreHorizontal, label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable private fun PostContextPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    PostContextControl(PostState(isLoggedIn = true, post = previewPost()),
        PostCardActions(null, null, null, null, {}, onEdit = {}, onDelete = {}, onShare = {}), {}, {})
}
@Preview @Composable private fun PostContextLightPreview() = PostContextPreview(false)
@Preview @Composable private fun PostContextDarkPreview() = PostContextPreview(true)
