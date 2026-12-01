package com.coffeepeek.admin.ui

import kotlin.test.*

class EditorialAppLinksTest {
    @Test fun publicEditorialLinksWorkForGuestsAndSignedInUsers() {
        val screen = Navigator.Screen.EditorialCollection("best-filter")
        assertEquals(screen, appLinkScreen("https://coffeepeek.by/picks/best-filter/?from=share#cafes"))
        assertEquals(screen, screen.appLinkDestination(false))
        assertEquals(screen, screen.appLinkDestination(true))
        with(Navigator) { assertTrue(screen.isHandledByRootNav()) }
    }

    @Test fun editorialLinkCannotPointToAnExternalHostOrAnotherRoute() {
        assertEquals("https://coffeepeek.by/picks/best-filter", editorialCollectionShareLink("/picks/best-filter"))
        for (path in listOf("//evil.example/picks/test", "/picks/a/extra", "/picks/../users/name", "/collections/id", "/picks/test?token=secret")) {
            assertNull(editorialCollectionShareLink(path))
        }
        for (slug in listOf("a%2fb", "%2e%2e", "a%00b", "test/edit", "UPPER", "a--b")) {
            assertEquals(Navigator.Screen.Main, appLinkScreen("https://coffeepeek.by/picks/$slug"))
        }
    }
}
