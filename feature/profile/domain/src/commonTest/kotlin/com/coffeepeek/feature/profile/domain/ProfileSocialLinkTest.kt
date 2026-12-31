package com.coffeepeek.feature.profile.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileSocialLinkTest {
    @Test
    fun buildsProfileAddressesFromUsernames() {
        assertEquals("https://www.instagram.com/coffee.peek", profileSocialLink(ProfileSocialNetwork.Instagram, "@coffee.peek")?.url)
        assertEquals("https://www.threads.com/@coffee_peek", profileSocialLink(ProfileSocialNetwork.Threads, " coffee_peek ")?.url)
        assertEquals("https://www.tiktok.com/@coffeepeek", profileSocialLink(ProfileSocialNetwork.TikTok, "coffeepeek")?.url)
    }

    @Test
    fun aPastedProfileAddressLeavesItsUsername() {
        val inputs = listOf("https://www.instagram.com/coffee.peek/?hl=ru", "threads.net/@coffee.peek", " @coffee.peek ", "coffee.peek")
        inputs.forEach { assertEquals("coffee.peek", profileSocialUsername(it), it) }
        assertEquals("", profileSocialUsername("@"))
    }

    @Test
    fun anAddressTypedLetterByLetterLeavesItsUsername() {
        listOf("https://www.instagram.com/coffee.peek", "https://www.threads.net/@coffee.peek", "tiktok.com/@coffee.peek").forEach { address ->
            assertEquals("coffee.peek", address.fold("") { typed, letter -> profileSocialUsername(typed + letter) }, address)
        }
    }

    @Test
    fun ignoresAnythingThatIsNotAUsername() {
        listOf(null, "", "@", "https://evil.example", "name/../x", "two words", "a".repeat(31)).forEach {
            assertNull(profileSocialLink(ProfileSocialNetwork.Instagram, it), "$it")
        }
    }
}
