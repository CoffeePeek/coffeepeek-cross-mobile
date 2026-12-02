package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.domain.model.*
import com.coffeepeek.feature.community.impl.ui.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import kotlin.test.*

class CommunityStoryTest {
    @Test fun ratingOnlyDoesNotInventPhotosNoteOrDrink() {
        val story = story(post())
        assertEquals(CommunityStoryPage("", emptyList(), 0), communityStoryPage(story, true, 1000.0) { 0.0 })
        assertNull(story.drink)
    }

    @Test fun longNoteAndExtraPhotosStayOnOneBoundedCard() {
        val note = ("Длинный отзыв ☕\n".repeat(100)) + "конец"
        val source = post(note = note).copy(photos = photos(5))
        val card = communityStoryPage(story(source), true, 1000.0) { it.length * 2.0 }
        assertTrue(card.note.endsWith("…"))
        assertTrue(note.startsWith(card.note.dropLast(1)))
        assertEquals(source.photos.details.take(2), card.photos)
        assertTrue(card.note.length * 2.0 + card.photoHeight + 24 + 28 <= 1000.0)
    }

    @Test fun textOnlyIsExplicitAndKeepsTheWholeShortNote() {
        val story = story(post().copy(photos = photos(5)))
        assertEquals(2, communityStoryPage(story, true, 1000.0) { 0.0 }.photos.size)
        assertTrue(communityStoryPage(story, false, 1000.0) { 0.0 }.photos.isEmpty())
    }

    @Test fun mappingRetainsCustomDrinkAndDoesNotExportFeedStatistics() {
        val source = post(note = "original\n\n%2\$s").copy(drink = PostDrink(null, "Авторский фильтр", null, null),
            helpfulCount = 99, photos = photos(1))
        val story = story(source)
        assertEquals(source.note, story.note)
        assertEquals("Авторский фильтр", story.drink)
        assertEquals("detail-0", story.photos.single())
        assertEquals("Name", story.author)
        assertEquals("2026-11-29", story.date)
    }

    @Test fun sharingOpensPreviewOnceAfterExistingAnalytics() {
        val events = mutableListOf<String>()
        val sharer = PostSharer("%1\$s %2\$s %3\$s", "%1\$s %2\$s", "User", "Shop",
            { events += "link" }, { _, caption -> events += caption })
        sharer.action(post()) { events += "analytics" }!!.invoke()
        assertEquals(2, events.size)
        assertEquals("analytics", events.first())
        assertTrue(events.last().endsWith("https://coffeepeek.by/check-ins/post"))
        assertNull(sharer.action(post().copy(visibility = PostVisibility.Private)))
        assertNull(sharer.action(post().copy(moderation = PostModeration.Rejected)))
    }

    @Test fun sourceRevokesOnWithdrawalContentChangeAndOwnerClose() = runTest {
        val source = post()
        val posts = MutableStateFlow(listOf(source))
        val owner = MutableStateFlow(true)
        val states = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { storySourceActive(source, posts, owner).collect(states::add) }
        runCurrent()
        posts.value = listOf(source.copy(helpfulCount = 5))
        runCurrent()
        assertEquals(listOf(true), states)
        posts.value = listOf(source.copy(note = "edited"))
        runCurrent()
        assertFalse(states.last())
        posts.value = listOf(source)
        owner.value = false
        runCurrent()
        assertFalse(states.last())
    }

    private fun story(post: CommunityPost) = communityStory(post, "caption https://coffeepeek.by/check-ins/post",
        "2026-11-29", "ru", CommunityStoryLabels("title", "card", "photo", "light", "dark", "instagram", "save",
            "more", "close", "loading", "failed", "saved", "retry", "previous", "next"), "User", "Shop")

    private fun photos(count: Int) = PostPhotos(List(count) { "original-$it" }, List(count) { "thumb-$it" }, List(count) { "detail-$it" })
}
