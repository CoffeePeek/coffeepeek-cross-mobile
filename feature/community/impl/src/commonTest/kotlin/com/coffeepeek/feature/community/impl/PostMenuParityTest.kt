package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.authorblocking.api.AuthorBlockActions
import com.coffeepeek.feature.authorblocking.api.AuthorReference
import com.coffeepeek.feature.community.api.CommunityNavigation
import com.coffeepeek.feature.community.api.CommunityPostNavigation
import com.coffeepeek.feature.community.domain.model.PostModeration
import com.coffeepeek.feature.community.domain.model.PostVisibility
import com.coffeepeek.feature.community.impl.post.PostState
import com.coffeepeek.feature.community.impl.timeline.CommunityState
import com.coffeepeek.feature.community.impl.ui.*
import kotlin.test.*

class PostMenuParityTest {
    private val blocks = object : AuthorBlockActions {
        override fun requestBlock(author: AuthorReference) = Unit
        override fun requestUnblock(author: AuthorReference) = Unit
    }
    private val sharer = PostSharer("%1\u0024s %2\u0024s %3\u0024s", "%1\u0024s %2\u0024s", "User", "Shop", {})

    @Test fun feedAndProfileOfferTheSameOwnerActionsForBothKindsAndPublicationStates() {
        for (home in listOf(false, true)) for (visibility in PostVisibility.entries) {
            for (moderation in listOf(PostModeration.Approved, PostModeration.Pending, PostModeration.Rejected)) {
                val post = post(slug = "me", home = home).copy(visibility = visibility, moderation = moderation)
                val feed = feedPostActions(post, CommunityState(isLoggedIn = true, ownAuthorSlug = "me"), {},
                    CommunityNavigation({}, { _, _, _ -> }, {}, {}, {}, {}), blocks, sharer, {}, { _, _, _ -> }, "Author")
                val profile = postActions(post, PostState(isLoggedIn = true, ownAuthorSlug = "me", post = post), {},
                    CommunityPostNavigation({}, {}, { _, _, _ -> }, {}, {}, {}), blocks, "Author", sharer) {}
                assertEquals(capabilities(feed), capabilities(profile), "$home/$visibility/$moderation")
            }
        }
    }

    private fun capabilities(actions: PostCardActions) = listOf(
        actions.onShare != null, actions.onEdit != null, actions.onHide != null,
        actions.onReport != null, actions.onDelete != null, actions.onBlock != null,
    )

    @Test fun feedAndPublicProfileOfferTheSameActionsForOtherAuthorsAndGuests() {
        for (signedIn in listOf(false, true)) {
            val post = post(slug = "other", home = true)
            val feed = feedPostActions(post, CommunityState(isLoggedIn = signedIn, ownAuthorSlug = "me"), {},
                CommunityNavigation({}, { _, _, _ -> }, {}, {}, {}, {}), blocks, sharer, {}, { _, _, _ -> }, "Author")
            val profile = postActions(post, PostState(isLoggedIn = signedIn, ownAuthorSlug = "me", post = post), {},
                CommunityPostNavigation({}, {}, { _, _, _ -> }, {}, {}, {}), blocks, "Author", sharer) {}
            assertEquals(capabilities(feed), capabilities(profile))
            assertTrue(profile.onShare != null)
            assertTrue(profile.onReport != null)
            assertTrue(profile.onBlock != null)
        }
    }
}
