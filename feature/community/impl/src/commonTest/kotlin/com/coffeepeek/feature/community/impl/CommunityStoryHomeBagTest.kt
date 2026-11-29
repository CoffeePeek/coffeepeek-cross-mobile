package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.domain.model.*
import com.coffeepeek.feature.community.impl.ui.communityStory
import com.coffeepeek.feature.community.impl.ui.matchesStory
import kotlin.test.*

class CommunityStoryHomeBagTest {
    @Test fun homeStoryRetainsTheOriginalShownBagAndNameSeparatelyFromPhotos() {
        val source = home().copy(photos = PostPhotos(listOf("photo"), emptyList(), listOf("detail")))
        val story = story(source)
        assertEquals("Ethiopia", story.title)
        assertEquals(CommunityStoryCoffeeBag("shown-bag", "Roaster"), story.coffeeBag)
        assertEquals(listOf("detail"), story.photos)
    }

    @Test fun hiddenOrBlankBagIsNotReconstructedFromTheCatalogue() {
        for (url in listOf(null, "", "  ")) {
            val source = home().let { it.copy(home = it.home!!.copy(shelfBagCardUrl = url, coffeeProductSlug = "coffee")) }
            assertNull(story(source).coffeeBag)
            assertEquals("Ethiopia", story(source).title)
        }
    }

    @Test fun unnamedShownBagUsesTheLocalizedBagFallback() {
        val source = home().let { it.copy(home = it.home!!.copy(beanName = " ", roasterName = " ")) }
        val story = story(source)
        assertEquals("Coffee bag", story.title)
        assertEquals(CommunityStoryCoffeeBag("shown-bag", null), story.coffeeBag)
    }

    @Test fun cafeStoryNeverUsesHomeBagFields() {
        val source = home().copy(isHome = false)
        assertNull(story(source).coffeeBag)
        assertEquals(source.shopName, story(source).title)
    }

    @Test fun sourceIsRevokedWhenTheAuthorHidesOrReplacesTheBag() {
        val original = home()
        for (url in listOf(null, "replacement-bag")) {
            val changed = original.copy(home = original.home!!.copy(shelfBagCardUrl = url))
            assertFalse(changed.matchesStory(original))
        }
    }

    private fun home() = post(home = true).copy(home = HomePreparation("2026-11-29", "hario-v60", "Ethiopia",
        18.0, 150, 5, roasterName = "Roaster", shelfBagCardUrl = "shown-bag"))

    private fun story(post: CommunityPost) = communityStory(post, "caption", "2026-11-29", "ru",
        CommunityStoryLabels("", "", "", "", "", "", "", "", "", "", "", "", "", "", ""),
        "User", "Shop", bagFallback = "Coffee bag")
}
