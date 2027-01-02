package com.coffeepeek.admin.di.contributions

import com.coffeepeek.admin.ui.screen.community.FeedSessions
import com.coffeepeek.feature.shop.domain.model.BranchCoffee
import com.coffeepeek.feature.shop.domain.model.BranchShelf
import com.coffeepeek.feature.shop.domain.repository.ShopDetailsRepository
import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.coffee.api.CoffeePickerItem
import com.coffeepeek.core.session.Session
import com.coffeepeek.feature.contributions.domain.model.CatalogOption
import com.coffeepeek.feature.contributions.domain.model.Catalogs
import com.coffeepeek.feature.contributions.domain.model.DrinkOption
import com.coffeepeek.feature.contributions.domain.model.ShopSnapshot
import com.coffeepeek.feature.contributions.domain.repository.ContributionCatalogSource
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalog
import com.coffeepeek.feature.roaster.api.PublicRoasterCatalogEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ContributionsAdaptersTest {
    @Test fun theAccountKeyIsTheUserIdElseTheTokenAndNullForAGuestOrAnInactiveSession() = runTest {
        val sessions = FeedSessions(null)
        val account = SessionContributionsAccount(sessions)
        assertNull(account.accountKey.first()); assertNull(account.currentAccountKey())
        sessions.applySession(Session("token", userId = "user-1"))
        assertEquals("user-1", account.accountKey.first()); assertEquals("user-1", account.currentAccountKey())
        sessions.applySession(Session("token-only"))
        assertEquals("token-only", account.currentAccountKey())
        sessions.applySession(Session(" ", userId = "user-1"))
        assertNull(account.currentAccountKey()); assertNull(account.accountKey.first())
    }

    @Test fun theRoasterOptionsAreThePublicRoasterCatalogEntriesWithTheirLogo() = runTest {
        val catalog = PublicRoasterCatalog { Result.success(listOf(PublicRoasterCatalogEntry("r1", "Roaster", "https://logo"), PublicRoasterCatalogEntry("r2", "Plain", null))) }
        assertEquals(listOf(CatalogOption("r1", "Roaster", "https://logo"), CatalogOption("r2", "Plain", null)), roasterOptions(catalog)().getOrThrow())
        val failing = PublicRoasterCatalog { Result.failure(IllegalStateException("offline")) }
        assertTrue(roasterOptions(failing)().isFailure)
    }

    @Test fun theFormsCatalogsAreTheContributionSourceUnchanged() = runTest {
        val source = object : ContributionCatalogSource {
            override suspend fun catalogs() = Result.success(Catalogs(beans = listOf(CatalogOption("b", "Arabica"))))
            override suspend fun shop(slug: String) = Result.success(ShopSnapshot(slug, "Cafe"))
            override suspend fun drinks() = Result.success(listOf(DrinkOption("espresso", "Эспрессо")))
        }
        val shops = object : ShopDetailsRepository {
            override suspend fun getDetails(shopId: String) = error("No shop detail read")
            override suspend fun getSimilarShops(slug: String) = Result.success(emptyList<com.coffeepeek.feature.shop.domain.model.SimilarShop>())
            override suspend fun getCoffeeShelf(slug: String) =
                Result.success(BranchShelf("a".repeat(64), listOf(BranchCoffee("coffee", "Kenya", "Roast", listOf(500)))))
        }
        val picker = object : CoffeePicker {
            override suspend fun search(query: String) =
                Result.success(listOf(CoffeePickerItem("coffee", "Kenya", "Roast", listOf(250, 250, 0))))
        }
        val catalogs = SourceContributionCatalogs(source, shops, picker)
        assertEquals(500, catalogs.shelf("cafe").getOrThrow().packs.single().grams)
        assertEquals(250, catalogs.packs("coffee", 1).getOrThrow().packs.single().grams)
        assertEquals(listOf("b"), catalogs.catalogs().getOrThrow().beans.map { it.id })
        assertEquals("Cafe", catalogs.shop("cafe-slug").getOrThrow().title)
        assertEquals(listOf("espresso"), catalogs.drinks().getOrThrow().map { it.slug })
    }
}
