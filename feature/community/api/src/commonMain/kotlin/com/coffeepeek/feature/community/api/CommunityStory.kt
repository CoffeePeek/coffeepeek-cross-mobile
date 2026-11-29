package com.coffeepeek.feature.community.api

import kotlinx.coroutines.flow.Flow

/** Display values for an explicitly shared public check-in; no feed controls or private fields. */
data class CommunityStory(
    val key: String, val author: String, val avatar: String?, val date: String,
    val title: String, val note: String, val rating: Double?, val drink: String?,
    val photos: List<String>, val caption: String, val labels: CommunityStoryLabels,
    val coffeeBag: CommunityStoryCoffeeBag? = null,
)

/** Only the bag snapshot explicitly shown in the original public home check-in. */
data class CommunityStoryCoffeeBag(val imageUrl: String, val roaster: String?)

data class CommunityStoryLabels(
    val title: String, val card: String, val photo: String, val light: String, val dark: String,
    val instagram: String, val save: String, val more: String, val close: String,
    val loading: String, val failed: String, val saved: String, val retry: String,
    val previous: String, val next: String,
    val collage: String = photo,
    val lightPattern: String = light, val darkPattern: String = dark,
    val authorRating: String = "",
)

/** The feature revokes the source on session replacement, withdrawal, content edit or disposal. */
class CommunityStorySource(val story: CommunityStory, val active: Flow<Boolean>, val isCurrent: () -> Boolean = { true })
