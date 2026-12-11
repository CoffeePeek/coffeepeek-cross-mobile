package com.coffeepeek.feature.community.impl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.text.intl.Locale
import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.domain.model.CommunityPost
import com.coffeepeek.feature.community.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

internal enum class CommunityStoryDestination { Instagram, Save, More }
internal enum class CommunityStoryDelivery { Success, Cancelled, Failure }
internal fun interface CommunityStorySender {
    suspend fun send(png: ByteArray, caption: String, destination: CommunityStoryDestination): CommunityStoryDelivery
}

@Composable
internal expect fun rememberCommunityStorySender(): CommunityStorySender?

@Composable
internal fun postSharer(host: CommunityHost, posts: List<CommunityPost>, scope: Any?, onClosed: () -> Unit = {}): PostSharer {
    var request by remember(scope, host.storyScope()) { mutableStateOf<Pair<CommunityPost, String>?>(null) }
    val latest = rememberUpdatedState(posts)
    val sender = rememberCommunityStorySender()
    val open: ((CommunityPost, String) -> Unit)? = if (sender == null) null else { post, caption -> request = post to caption }
    val source = request?.takeIf { (post, _) -> latest.value.any { it.matchesStory(post) } }
    LaunchedEffect(source) { if (source == null) request = null }
    if (source != null && sender != null) StoryShareRequest(source, host, sender,
        { latest.value.any { it.matchesStory(source.first) } }, {
            request = null
            onClosed()
        })
    return PostSharer(stringResource(Res.string.community_share_shop), stringResource(Res.string.community_share_home),
        stringResource(Res.string.community_user), stringResource(Res.string.community_shop_default),
        {
            host.share(it)
            onClosed()
        }, open)
}

@Composable
private fun StoryShareRequest(request: Pair<CommunityPost, String>, host: CommunityHost,
    sender: CommunityStorySender, valid: () -> Boolean, dismiss: () -> Unit) {
    val story = communityStory(request.first, request.second, host.displayDate(request.first.createdAt),
        Locale.current.language, communityStoryLabels(), stringResource(Res.string.community_user),
        stringResource(Res.string.community_shop_default), host.brewMethodLabel, stringResource(Res.string.community_shelf_bag))
    val attributed = CommunityStorySender { png, caption, destination ->
        val text = if (destination == CommunityStoryDestination.More) host.prepareStoryCaption(caption) else caption
        if (text == null || !valid()) CommunityStoryDelivery.Cancelled else sender.send(png, text, destination)
    }
    CommunityStoryShareSheet(story, host, attributed, MaterialTheme.colorScheme.background.red < .2f, valid, dismiss)
}
