package com.coffeepeek.feature.profile.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileSocialLinkTest {
    @Test
    fun buildsProfileAddressesFromUsernames() {
        assertEquals("https://www.instagram.com/coffee.peek", profileSocialLink(ProfileSocialNetwork.Instagram, "@coffee.peek")?.url)
        assertEquals("https://www.threads.com/@coffee_peek", profileSocialLink(ProfileSocialNetwork.Threads, " coffee_peek ")?.url)
        assertEquals("https://t.me/coffee_peek", profileSocialLink(ProfileSocialNetwork.Telegram, "@coffee_peek")?.url)
    }

    @Test
    fun aPastedProfileAddressLeavesItsUsername() {
        val inputs = listOf("https://www.instagram.com/coffee.peek/?hl=ru", "threads.net/@coffee.peek", " @coffee.peek ", "coffee.peek")
        inputs.forEach { assertEquals("coffee.peek", profileSocialUsername(it), it) }
        assertEquals("", profileSocialUsername("@"))
    }

    @Test
    fun anAddressTypedLetterByLetterLeavesItsUsername() {
        listOf("https://www.instagram.com/coffee.peek", "https://www.threads.net/@coffee.peek", "t.me/coffee.peek").forEach { address ->
            assertEquals("coffee.peek", address.fold("") { typed, letter -> profileSocialUsername(typed + letter) }, address)
        }
    }

    @Test
    fun ignoresAnythingThatIsNotAUsername() {
        listOf(null, "", "@", "https://evil.example", "name/../x", "two words", "a".repeat(31)).forEach {
            assertNull(profileSocialLink(ProfileSocialNetwork.Instagram, it), "$it")
        }
    }

    @Test
    fun telegramHasItsOwnUsernameRule() {
        listOf("peek", "Coffee_Peek1", "a".repeat(32)).forEach {
            assertEquals(it, profileSocialLink(ProfileSocialNetwork.Telegram, it)?.username)
        }
        listOf("abc", "1peek", "_peek", "coffee.peek", "пик_кофе", "a".repeat(33)).forEach {
            assertNull(profileSocialLink(ProfileSocialNetwork.Telegram, it), it)
        }
    }
}
