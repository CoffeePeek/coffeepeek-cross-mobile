package com.coffeepeek.feature.community.impl.ui

import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.domain.model.CommunityPost
import com.coffeepeek.feature.community.domain.rules.shareLink

internal fun CommunityPost.matchesStory(source: CommunityPost): Boolean =
    id == source.id && isHome == source.isHome && contentRevision == source.contentRevision &&
        shareLink() != null && author == source.author && shopName == source.shopName && note == source.note &&
        photos == source.photos && rating == source.rating && drink == source.drink && home == source.home

internal fun communityStory(post: CommunityPost, caption: String, date: String, language: String,
    labels: CommunityStoryLabels, userFallback: String, shopFallback: String,
    methodLabel: (String) -> String? = { null }, bagFallback: String = shopFallback): CommunityStory = CommunityStory(
    key = "${post.isHome}:${post.id}:${post.contentRevision}", author = post.author.name.ifBlank { userFallback },
    avatar = post.author.avatarUrl, date = date,
    title = storyTitle(post, shopFallback, bagFallback),
    note = post.note, rating = nativePostAverage(post),
    drink = post.drink?.displayName(language) ?: post.home?.brewMethodCode?.let(methodLabel),
    photos = post.photos.originals.indices.mapNotNull { post.photos.inlineSource(it) },
    caption = caption, labels = labels, coffeeBag = storyCoffeeBag(post),
)

private fun storyCoffeeBag(post: CommunityPost): CommunityStoryCoffeeBag? {
    val home = post.home?.takeIf { post.isHome } ?: return null
    val image = home.shelfBagCardUrl?.takeIf(String::isNotBlank) ?: return null
    return CommunityStoryCoffeeBag(image, home.roasterName?.takeIf(String::isNotBlank))
}

private fun storyTitle(post: CommunityPost, shopFallback: String, bagFallback: String): String {
    if (!post.isHome) return post.shopName.ifBlank { shopFallback }
    return post.home?.beanName?.takeIf(String::isNotBlank) ?: if (storyCoffeeBag(post) != null) bagFallback else shopFallback
}
