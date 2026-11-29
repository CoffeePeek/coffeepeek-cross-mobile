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
    methodLabel: (String) -> String? = { null }): CommunityStory = CommunityStory(
    key = "${post.isHome}:${post.id}:${post.contentRevision}", author = post.author.name.ifBlank { userFallback },
    avatar = post.author.avatarUrl, date = date,
    title = if (post.isHome) post.home?.beanName?.takeIf(String::isNotBlank) ?: shopFallback else post.shopName.ifBlank { shopFallback },
    note = post.note, rating = nativePostAverage(post),
    drink = post.drink?.displayName(language) ?: post.home?.brewMethodCode?.let(methodLabel),
    photos = post.photos.originals.indices.mapNotNull { post.photos.inlineSource(it) },
    caption = caption, labels = labels,
)
