package com.coffeepeek.admin.di.shelf

import com.coffeepeek.admin.di.coffee.coffeeModule
import com.coffeepeek.admin.di.coffee.featureCoffeeScreenRenderer
import com.coffeepeek.admin.di.checkinhistory.FeatureHomeCheckInDetailRenderer
import com.coffeepeek.admin.di.checkinhistory.HistoryHomeEditorFactory
import com.coffeepeek.admin.di.checkinhistory.checkInHistoryModule
import com.coffeepeek.admin.di.catalog.BrewMethodCatalog
import com.coffeepeek.admin.di.shop.AppShopCheckInDateFormatter
import com.coffeepeek.admin.di.shop.shopCheckInModule
import com.coffeepeek.admin.di.homecheckin.FeatureCheckInCreateFlowRenderer
import com.coffeepeek.admin.di.homecheckin.homeCheckInModule
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.network.SessionCredentials
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.coffee.api.CoffeePicker
import com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationShelfBagReader
import com.coffeepeek.feature.shelf.api.ShelfEntry
import com.coffeepeek.feature.shelf.api.ShelfScannerPreparation
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.domain.repository.ShelfRepository
import kotlinx.coroutines.flow.Flow
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.core.Koin
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertNotNull

class IosShelfModuleTest {
    @Test fun graphResolvesLazilyWithoutSessionsCredentialsOrModels() {
        val client = ApiClients("https://fixture.invalid", "${NSTemporaryDirectory()}shelf-${NSUUID().UUIDString}", false,
            credentials = object : SessionCredentials {
                override suspend fun load(): SessionTokens? { error("Unexpected credentials read") }
                override suspend fun save(tokens: SessionTokens?) { error("Unexpected credentials write") }
                override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?): Boolean = false
            },
            refreshWith = { { Result.failure(IllegalStateException("unused")) } })
        val sessions = object : SessionReader {
            override fun peekSession(): Session? = error("Resolving the graph must not read the session")
            override fun isActiveSession(session: Session?): Boolean = error("Unexpected session check")
            override fun observeSession(): Flow<Session?> = error("Unexpected session observation")
            override suspend fun getSession(): Session? = error("Unexpected session load")
        }
        val requested = mutableListOf<String>()
        val app = shelfApplication(client, requested)
        try {
            assertShelfGraph(app.koin)
            assertEquals(listOf("ShelfSegmenterURL", "ShelfInpainterURL"), requested)
        } finally {
            app.close()
            client.client.close()
            client.plainClient.close()
            client.uploadClient.close()
        }
    }

    private fun shelfClient() = ApiClients("https://fixture.invalid", "${NSTemporaryDirectory()}shelf-${NSUUID().UUIDString}", false,
        credentials = object : SessionCredentials {
            override suspend fun load(): SessionTokens? { error("Unexpected credentials read") }
            override suspend fun save(tokens: SessionTokens?) { error("Unexpected credentials write") }
            override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?): Boolean = false
        },
        refreshWith = { { Result.failure(IllegalStateException("unused")) } })

    private fun unreadSessions() = object : SessionReader {
        override fun peekSession(): Session? = error("Resolving the graph must not read the session")
        override fun isActiveSession(session: Session?): Boolean = error("Unexpected session check")
        override fun observeSession(): Flow<Session?> = error("Unexpected session observation")
        override suspend fun getSession(): Session? = error("Unexpected session load")
    }

    private fun shelfApplication(client: ApiClients, requested: MutableList<String>) = koinApplication {
        modules(com.coffeepeek.admin.di.community.communityWritesTestModule(), module {
            single { client }
            single<SessionReader> { unreadSessions() }
            single<BrewMethodCatalog> { BrewMethodCatalog { error("Resolving the graph must not read brew methods") } }
            single<com.coffeepeek.feature.roaster.api.PublicRoasterCatalog> {
                com.coffeepeek.feature.roaster.api.PublicRoasterCatalog { error("Resolving the graph must not load roasters") }
            }
        }, coffeeModule(), homeCheckInModule(apiBaseUrl = "https://fixture.invalid"),
            checkInHistoryModule(apiBaseUrl = "https://fixture.invalid"),
            shopCheckInModule(AppShopCheckInDateFormatter()) { error("Shelf must not access shop drafts") },
            iosShelfModule("https://fixture.invalid") { key ->
                requested += key
                "https://models.invalid/$key"
            })
    }

    private fun assertShelfGraph(koin: Koin) {
        assertSame(koin.get<ShelfRepository>(), koin.get<ShelfRepository>())
        assertSame(koin.get<BagScanner>(), koin.get<BagScanner>())
        assertSame(koin.get<ShelfScannerPreparation>(), koin.get<ShelfScannerPreparation>())
        assertSame(koin.get<ShelfEntry>(), koin.get<com.coffeepeek.feature.shelf.impl.IosShelfFeature>().entry)
        assertSame(koin.get<com.coffeepeek.feature.shelf.api.ShelfProfileEntry>(),
            koin.get<com.coffeepeek.feature.shelf.api.ShelfProfileEntry>())
        koin.get<CoffeePicker>()
        koin.get<HomePreparationShelfBagReader>()
        assertSame(koin.get<FeatureCheckInCreateFlowRenderer>(), koin.get<FeatureCheckInCreateFlowRenderer>())
        assertSame(koin.get<HistoryHomeEditorFactory>(), koin.get<HistoryHomeEditorFactory>())
        assertSame(koin.get<FeatureHomeCheckInDetailRenderer>(), koin.get<FeatureHomeCheckInDetailRenderer>())
        assertNotNull(featureCoffeeScreenRenderer(koin.get()))
    }

    @Test fun theTimeZoneOffsetFollowsTheDevice() {
        val offset = IosShelfTimeZone.offsetSeconds(1_761_696_000)
        assertEquals(true, offset in -14 * 3600..14 * 3600)
    }
}
