package com.coffeepeek.admin.di.roaster

import androidx.compose.ui.Modifier
import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.core.media.ImageUrlFetcher
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.roaster.domain.model.RoasterAddress
import com.coffeepeek.feature.roaster.domain.model.RoasterCoffeeShelf
import com.coffeepeek.feature.roaster.domain.model.RoasterDetails
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBag
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBagImage
import com.coffeepeek.feature.roaster.domain.model.RoasterSummary
import com.coffeepeek.feature.roaster.domain.repository.RoasterRepository
import com.coffeepeek.feature.roaster.impl.NativeRoasterDetailHost
import com.coffeepeek.feature.roaster.impl.createNativeRoasterDetailSession
import com.coffeepeek.feature.settings.api.LanguagePort
import com.coffeepeek.feature.settings.domain.AppLanguage
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class IosRoasterLifetimeTest {
    private val dispatcher = StandardTestDispatcher()
    private val accounts = Accounts()
    private val language = object : LanguagePort {
        override fun current() = AppLanguage.RUSSIAN
        override fun observe() = flowOf(current())
        override suspend fun set(language: AppLanguage) = Result.success(Unit)
    }
    @BeforeTest fun before() = Dispatchers.setMain(dispatcher)
    @AfterTest fun after() = Dispatchers.resetMain()

    @Test fun credentialsRefreshPreservesTheHostButAccountReplacementRevokesItPermanently() = runTest(dispatcher) {
        val source = Probe(language, accounts)
        val states = mutableListOf<Boolean>()
        val observation = source.observeCurrent(states::add)
        runCurrent()
        accounts.session.value = Session("refreshed", userId = "a")
        runCurrent()
        assertTrue(source.isCurrent())
        accounts.replace("b")
        runCurrent()
        assertFalse(source.isCurrent())
        assertEquals(false, states.last())
        accounts.replace("a")
        assertFalse(source.isCurrent())
        observation.cancel()
        source.close()
    }

    @Test fun closingCancelsImageStreamsAndDisablesRetainedNativeActions() = runTest(dispatcher) {
        var imageCancelled = false
        val source = Probe(language, accounts) { imageCancelled = true }
        var frames = 0
        source.loadImage("fixture") { frames++ }
        runCurrent()
        assertEquals(1, frames)
        source.close()
        source.act()
        runCurrent()
        assertTrue(imageCancelled)
        assertFalse(source.acted)
    }

    @Test fun theCoffeeShelfSnapshotPagesAndOpensOnlyLoadedCoffees() = runTest(dispatcher) { shelf { source, _, opened ->
        runCurrent()
        val first = assertNotNull(source.current().coffeeShelf)
        assertEquals(listOf(9, 3), listOf(first.items.size, first.previewItems.size))
        assertEquals(IosRoasterShelfBag("coffee-0", "Coffee 0", "30.5", "BYN", "250", "https://m/0.webp", "https://m/0.jpg"), first.items[0])
        assertEquals(IosRoasterShelfBag("coffee-1", "Coffee 1", "30.5", "BYN", null, null, null), first.items[1])
        source.coffee("coffee-10") // still in the blurred preview
        source.loadMoreCoffees()
        runCurrent()
        assertEquals(20, source.current().coffeeShelf?.items?.size)
        assertEquals(false, source.current().coffeeShelf?.hasMore)
        source.coffee("coffee-10")
        runCurrent()
        assertEquals(listOf("coffee-10"), opened)
    } }

    @Test fun anotherAccountHidesTheShelfAndIgnoresLateShelfCommands() = runTest(dispatcher) { shelf { source, repository, opened ->
        runCurrent()
        accounts.replace("b")
        runCurrent()
        assertNull(source.current().coffeeShelf)
        source.loadMoreCoffees()
        source.coffee("coffee-4")
        runCurrent()
        assertTrue(repository.offsets.isEmpty())
        assertTrue(opened.isEmpty())
    } }

    private suspend fun shelf(block: suspend (IosRoasterDetail, ShelfRepository, List<String>) -> Unit) {
        val repository = ShelfRepository()
        val opened = mutableListOf<String>()
        val host = NativeRoasterDetailHost({}, {}, opened::add, {}, {}, {}, Modifier)
        val images = HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) })
        val session = createNativeRoasterDetailSession("roast", repository)
        val source = IosRoasterDetail(session, host, language, accounts,
            IosCatalogueMedia(ImageUrlFetcher(images, images), "https://example.test"), { null })
        val events = source.observeEvents()
        try { block(source, repository, opened) } finally {
            events.cancel(); source.close(); session.close(); images.close()
        }
    }

    private class ShelfRepository : RoasterRepository {
        val offsets = mutableListOf<Int>()
        private fun bag(index: Int) = RoasterShelfBag("bag-$index", "coffee-$index", "Coffee $index", null,
            if (index % 2 == 0) RoasterShelfBagImage.Cutout("https://m/$index.webp", "https://m/$index.jpg", .7f) else RoasterShelfBagImage.Card(null),
            30.5, "BYN", if (index % 2 == 0) 250 else null)
        private fun window(offset: Int, limit: Int) = (offset until minOf(offset + limit, 20)).map(::bag).let { items ->
            RoasterCoffeeShelf(20, offset + limit < 20, "v1", items, (offset + limit until minOf(offset + limit + 3, 20)).map(::bag), offset + items.size)
        }
        override suspend fun getRoasters() = Result.success(emptyList<RoasterSummary>())
        override suspend fun getRoaster(slug: String) = Result.success(RoasterDetails(slug, RoasterAddress(slug, "/roasters/$slug", 1, false),
            "Roast", null, null, null, emptyList(), emptyList(), window(0, 9)))
        override suspend fun getRoasterCoffeeShelfPage(slug: String, offset: Int, limit: Int, shelfVersion: String): Result<RoasterCoffeeShelf> {
            offsets += offset
            return Result.success(window(offset, limit))
        }
    }

    private class Accounts : SessionReader {
        val session = MutableStateFlow<Session?>(Session("fixture", userId = "a"))
        private var generation = 0L
        override fun accountGeneration() = generation
        override fun peekSession() = session.value
        override fun isActiveSession(session: Session?) = session != null && session == this.session.value
        override fun observeSession() = session
        override suspend fun getSession() = session.value
        fun replace(id: String) {
            generation++
            session.value = Session("fixture-$generation", userId = id)
        }
    }
    private class Probe(language: LanguagePort, accounts: SessionReader, onImageCancelled: () -> Unit = {}) :
        IosRoasterScreen(language, accounts, { _, _ -> flow {
            try { emit(null); awaitCancellation() } finally { onImageCancelled() }
        } }) {
        var acted = false
        fun act() = guarded { acted = true }
        fun observeCurrent(receive: (Boolean) -> Unit) = observe(flowOf(Unit)) { receive(isCurrent()) }
    }
}
