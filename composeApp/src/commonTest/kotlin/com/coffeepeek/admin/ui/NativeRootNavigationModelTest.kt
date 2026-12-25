package com.coffeepeek.admin.ui

import kotlin.test.*

class NativeRootNavigationModelTest {
    private fun profileReturn() = Navigator.NavEvent.ReturnToProfile(
        RootNavigationOrigin(RootNavigationSession(true, "owner", 1)))

    @Test fun savedCollectionReturnsFromTheLibraryToTheProfileRoot() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.ProfileTab)))
        val profile = model.actual.stacks[2].first()
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionsLibrary)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionEditor())))
        model.confirm(model.plan(profileReturn()))
        assertEquals(2, model.actual.selected)
        assertEquals(listOf(profile), model.actual.stacks[2])
        model.confirm(model.plan(Navigator.NavEvent.PopBack))
        assertEquals(listOf(profile), model.actual.stacks[2])
    }

    @Test fun savedCollectionFromAnotherTabCannotReappearWhenThatTabIsReopened() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.ProfileTab)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionsLibrary)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.FeedTab)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.UserProfile("own"))))
        val source = model.actual.stacks[0]
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionsLibrary)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionEditor("edited"))))
        model.confirm(model.plan(profileReturn()))
        assertEquals(2, model.actual.selected)
        assertEquals(1, model.actual.stacks[2].size)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.FeedTab)))
        assertEquals(source, model.actual.stacks[0])
    }

    @Test fun savedCollectionFromTheProfilePreviewClearsTheEditorWithoutALibrary() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.ProfileTab)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.CollectionEditor("edited"))))
        model.confirm(model.plan(profileReturn()))
        assertEquals(listOf(Navigator.Screen.ProfileTab), model.actual.stacks[2].map { it.screen })
    }

    @Test fun authFormsReplaceOneAnotherAndPreserveTheEntryScreen() {
        val model = NativeRootNavigationModel(false)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.Auth)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.Register)))
        assertEquals(listOf(Navigator.Screen.FeedTab, Navigator.Screen.ShopDetail("shop"), Navigator.Screen.Register),
            model.actual.stacks[0].map { it.screen })
    }
    @Test fun reopeningAnExistingProfileReturnsToItsOriginalEntryIdentity() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.UserProfile("person", "Before"))))
        val profile = model.actual.stacks[0].last()
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.UserProfile("person", "After"))))
        assertEquals(profile, model.actual.stacks[0].last())
        assertEquals(2, model.actual.stacks[0].size)
    }
    @Test fun aCancelledNativePopKeepsTheOriginalStackUntilUIKitConfirmsTheResult() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        val original = model.actual
        assertEquals(1, model.plan(Navigator.NavEvent.PopBack).stacks[0].size)
        assertEquals(original, model.actual)
        model.confirm(original)
        assertEquals(original, model.actual)
    }
    @Test fun selectingATabRootClearsOnlyItsStackWhereasARegularTabTapRetainsIt() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ProfileTab)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.FeedTab)))
        assertEquals(2, model.actual.stacks[0].size)
        model.confirm(model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.FeedTab)))
        assertEquals(1, model.actual.stacks[0].size)
    }
    @Test fun appLinksReplaceTheCurrentInnerStackAndRespectGuestProfileGating() {
        val model = NativeRootNavigationModel(false)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        model.confirm(model.planLink(Navigator.Screen.UserProfile("person")))
        assertEquals(listOf(Navigator.Screen.FeedTab, Navigator.Screen.Auth), model.actual.stacks[0].map { it.screen })
    }
    @Test fun businessModeUsesTheExistingTabPolicyAndCannotSelectAHiddenTab() {
        val model = NativeRootNavigationModel(true)
        model.configure(true, true)
        assertEquals(listOf(4, 3), model.visibleTabs)
        assertEquals(4, model.actual.selected)
        assertEquals(model.actual, model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.FeedTab)))
    }
    @Test fun switchingModesKeepsSubsequentNavigationInsideTheVisibleRoots() {
        val model = NativeRootNavigationModel(true)
        model.confirm(model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.ProfileTab)))
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("personal"))))
        model.configure(true, true)
        model.confirm(model.plan(Navigator.NavEvent.PopBack))
        assertEquals(4, model.actual.selected)
        assertEquals(listOf(Navigator.Screen.BusinessTab), model.actual.stacks[4].map { it.screen })
        model.configure(true, false)
        model.confirm(model.planLink(Navigator.Screen.ShopDetail("personal-again")))
        assertEquals(0, model.actual.selected)
        assertEquals(Navigator.Screen.ShopDetail("personal-again"), model.actual.stacks[0].last().screen)
    }
    @Test fun staleBusinessModeCannotGiveTheGuestAHiddenBusinessRoot() {
        val model = NativeRootNavigationModel(false, businessMode = true)
        assertEquals(listOf(0, 1, 2, 3), model.visibleTabs)
        assertEquals(0, model.actual.selected)
        assertEquals(model.actual, model.plan(Navigator.NavEvent.SelectTab(Navigator.Screen.BusinessTab)))
    }
    @Test fun aRootOrUnknownWebLinkReturnsToTheSelectedRootWithoutPushingMain() {
        val model = NativeRootNavigationModel(false)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ShopDetail("shop"))))
        val root = model.actual.stacks[0].first()
        model.confirm(model.planLink(Navigator.Screen.Main))
        assertEquals(listOf(root), model.actual.stacks[0])
    }
    @Test fun aRestoredRetiredPasswordRouteOpensTheNativeLoginForm() {
        val model = NativeRootNavigationModel(false)
        model.confirm(model.plan(Navigator.NavEvent.NavigateTo(Navigator.Screen.ResetPassword("retired"))))
        assertEquals(Navigator.Screen.Auth, model.actual.stacks[0].last().screen)
    }

    @Test fun everyLinkedScreenSurvivesADuplicateCallbackForGuestsAndMembers() {
        val postId = "6966d36f-f903-ccf8-8009-1a651d0c58ad"
        val paths = listOf("shops/cafe", "roasters/roast", "coffees/ethiopia", "users/glasha", "picks/best-filter",
            "check-ins/$postId", "collections/$postId", "coffee-shops/cafe?checkin=1")
        for (loggedIn in listOf(false, true)) for (path in paths) {
            val link = checkNotNull(appLinkScreen("https://coffeepeek.by/$path"))
            val model = NativeRootNavigationModel(loggedIn)
            model.confirm(model.planLink(link))
            val shown = model.actual
            assertEquals(listOf(Navigator.Screen.FeedTab, link.appLinkDestination(loggedIn)), shown.stacks[0].map { it.screen }, path)
            assertSame(shown, model.planLink(link), path)
        }
    }

    @Test fun duplicateShopCallbacksKeepTheControllerButBackAllowsReopen() {
        val shop = Navigator.Screen.ShopDetail("cafe")
        val model = NativeRootNavigationModel(false)
        model.confirm(model.planLink(shop))
        val first = model.actual
        assertEquals(shop, first.stacks[first.selected].last().screen)
        assertSame(first, model.planLink(shop))
        model.confirm(model.plan(Navigator.NavEvent.PopBack))
        assertEquals(1, model.actual.stacks[first.selected].size)
        val reopened = model.planLink(shop)
        assertNotEquals(first.stacks[first.selected].last().key, reopened.stacks[first.selected].last().key)
        val qr = Navigator.Screen.ShopDetail("cafe", openCheckIn = true)
        model.confirm(model.planLink(qr))
        assertEquals(Navigator.Screen.ShopCheckInSignIn("cafe"), model.actual.stacks[first.selected].last().screen)
        assertSame(model.actual, model.planLink(qr))
        val member = NativeRootNavigationModel(true)
        assertEquals(qr, member.planLink(qr).stacks[member.actual.selected].last().screen)
    }
}
