package com.coffeepeek.feature.community.impl.ui

import androidx.compose.runtime.Composable
import com.coffeepeek.feature.community.api.CommunityStoryLabels
import com.coffeepeek.feature.community.impl.resources.*
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

@Composable
internal fun communityStoryLabels() = CommunityStoryLabels(
    stringResource(Res.string.community_story_title), stringResource(Res.string.community_story_card),
    stringResource(Res.string.community_story_photo), stringResource(Res.string.community_story_light),
    stringResource(Res.string.community_story_dark), stringResource(Res.string.community_story_instagram),
    stringResource(Res.string.community_story_save), stringResource(Res.string.community_story_more),
    stringResource(Res.string.community_cancel), stringResource(Res.string.community_story_loading),
    stringResource(Res.string.community_story_failed), stringResource(Res.string.community_story_saved),
    stringResource(Res.string.community_retry), stringResource(Res.string.community_story_previous),
    stringResource(Res.string.community_story_next),
    stringResource(Res.string.community_story_collage),
    stringResource(Res.string.community_story_light_pattern), stringResource(Res.string.community_story_dark_pattern),
    stringResource(Res.string.community_story_author_rating),
)

internal suspend fun NativeCommunityResources.storyLabels() = CommunityStoryLabels(
    text(Res.string.community_story_title), text(Res.string.community_story_card),
    text(Res.string.community_story_photo), text(Res.string.community_story_light),
    text(Res.string.community_story_dark), text(Res.string.community_story_instagram),
    text(Res.string.community_story_save), text(Res.string.community_story_more),
    text(Res.string.community_cancel), text(Res.string.community_story_loading),
    text(Res.string.community_story_failed), text(Res.string.community_story_saved),
    text(Res.string.community_retry), text(Res.string.community_story_previous), text(Res.string.community_story_next),
    text(Res.string.community_story_collage),
    text(Res.string.community_story_light_pattern), text(Res.string.community_story_dark_pattern),
    text(Res.string.community_story_author_rating),
)
