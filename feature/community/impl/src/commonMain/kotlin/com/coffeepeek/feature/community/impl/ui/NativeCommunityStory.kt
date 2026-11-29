package com.coffeepeek.feature.community.impl.ui

import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.domain.model.CommunityPost
import com.coffeepeek.feature.community.impl.sharer
import com.coffeepeek.feature.community.impl.resources.*
import kotlinx.coroutines.flow.*

internal suspend fun NativeCommunityResources.storySharer(host: CommunityNativeHost,
    posts: Flow<List<CommunityPost>>, active: Flow<Boolean>, current: (CommunityPost) -> Boolean): PostSharer {
    val send = host.shareStory ?: return sharer(host.share)
    val labels = storyLabels()
    val user = text(Res.string.community_user)
    val shop = text(Res.string.community_shop_default)
    val bag = text(Res.string.community_shelf_bag)
    return sharer(host.share) { post, caption ->
        val validity = storySourceActive(post, posts, active)
        send(CommunityStorySource(communityStory(post, caption, host.displayDate(post.createdAt), language,
            labels, user, shop, host.brewMethodLabel, bag), validity) { current(post) })
    }
}

internal fun storySourceActive(post: CommunityPost, posts: Flow<List<CommunityPost>>, active: Flow<Boolean>): Flow<Boolean> =
    combine(posts, active) { latest, usable -> usable && latest.any { it.matchesStory(post) } }.distinctUntilChanged()
