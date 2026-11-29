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
        assertEquals(listOf(CommunityStoryPage("", emptyList())), communityStoryPages(story, true) { 0.0 })
        assertNull(story.drink)
    }

    @Test fun fullNoteAndEveryPhotoSurvivePaginationInOrder() {
        val note = ("Длинный отзыв ☕\n".repeat(100)) + "конец"
        val source = post(note = note).copy(photos = photos(5))
        val pages = communityStoryPages(story(source), true) { it.length * 12.0 }
        assertEquals(note, pages.joinToString("") { it.note })
        assertEquals(source.photos.details, pages.flatMap { it.photos })
        assertTrue(pages.all { it.photos.size <= 2 })
    }

    @Test fun backgroundKeepsOnePhotoPerPageAndTextOnlyIsExplicit() {
        val story = story(post().copy(photos = photos(5)))
        assertEquals(5, communityStoryPages(story, true, 1) { 0.0 }.size)
        assertTrue(communityStoryPages(story, false) { 0.0 }.all { it.photos.isEmpty() })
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
