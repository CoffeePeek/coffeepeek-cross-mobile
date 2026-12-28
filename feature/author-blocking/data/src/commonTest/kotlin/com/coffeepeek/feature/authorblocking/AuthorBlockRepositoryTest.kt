package com.coffeepeek.feature.authorblocking

import com.coffeepeek.feature.authorblocking.api.AuthorBlockingAccount
import com.coffeepeek.feature.authorblocking.data.AuthorBlockRepositoryImpl
import com.coffeepeek.core.network.HttpClientFactory
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.test.*

class AuthorBlockRepositoryTest {
    private val headers = headersOf(HttpHeaders.ContentType, "application/json")
    private fun page(items: String = "", cursor: String? = null, revision: String = "r") =
        """{"isSuccess":true,"data":{"items":[$items],"nextCursor":${cursor?.let { "\"$it\"" } ?: "null"},"revision":"$revision"}}"""
    private fun author(id: String, slug: String = id) = """{"authorId":"$id","userName":"Author $id","address":{"slug":"$slug"}}"""
    private fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test fun loadsEveryPageAndResolvesPreviousSlugBeforeBlocking(): Unit = runBlocking {
        val methods = mutableListOf<String>()
        val client = HttpClientFactory(MockEngine { request ->
            methods += "${request.method.value} ${request.url.encodedPath}"
            assertEquals("no-store", request.headers[HttpHeaders.CacheControl])
            when {
                request.method == HttpMethod.Put -> {
                    assertEquals("/api/v1/me/blocks/opaque-new", request.url.encodedPath)
                    respond("""{"data":{"authorId":"opaque-new","isBlocked":true}}""", headers = headers)
                }
                request.url.encodedPath.startsWith("/api/Users/") -> {
                    assertEquals("/api/Users/old%20%2F%20slug", request.url.encodedPath)
                    respond("""{"data":{"authorId":"opaque-new"}}""", headers = headers)
                }
                request.url.parameters["cursor"] == "next" -> respond(page(author("b")), headers = headers)
                else -> respond(page(author("a"), "next"), headers = headers)
            }
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            repo.refresh().getOrThrow()
            assertEquals(setOf("a", "b"), repo.visibility.value.blockedIds)
            repo.setBlocked(null, "old / slug", "New author", null, true).getOrThrow()
            assertEquals(setOf("a", "b", "opaque-new"), repo.visibility.value.blockedIds)
            assertTrue(repo.visibility.value.hides("opaque-new", "renamed-slug"))
            assertEquals(1, methods.count { it.startsWith("PUT") })
        } finally { repo.close(); client.close() }
    }

    @Test fun signingInRequestsNothingAndTheFirstBlockStillKeepsTheExistingOnes(): Unit = runBlocking {
        var requests = 0
        val client = HttpClientFactory(MockEngine { request ->
            requests++
            if (request.method == HttpMethod.Put) respond("""{"data":{"authorId":"b","isBlocked":true}}""", headers = headers)
            else respond(page(author("a")), headers = headers)
        }).api("https://api.example")
        val account = FakeAccount()
        val repo = AuthorBlockRepositoryImpl(client, account, scope())
        try {
            account.switchTo("b")
            assertEquals(0, requests)
            assertFalse(repo.visibility.value.hides("anyone", "anyone"))
            repo.setBlocked("b", null, "Author b", null, true).getOrThrow()
            assertEquals(setOf("a", "b"), repo.visibility.value.blockedIds)
        } finally { repo.close(); client.close() }
    }

    @Test fun theFirstChangeInvalidatesScreensExactlyOnce(): Unit = runBlocking {
        for (block in listOf(true, false)) {
            val client = HttpClientFactory(MockEngine { request ->
                when (request.method) {
                    HttpMethod.Get -> respond(page(author("a")), headers = headers)
                    else -> respond("""{"data":{"authorId":"${if (block) "b" else "a"}","isBlocked":$block}}""", headers = headers)
                }
            }).api("https://api.example")
            val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
            try {
                val before = repo.visibility.value.revision
                val id = if (block) "b" else "a"
                repo.setBlocked(id, null, "Author", null, block).getOrThrow()
                assertEquals(if (block) setOf("a", "b") else emptySet(), repo.visibility.value.blockedIds)
                assertEquals(before + 1, repo.visibility.value.revision)
            } finally { repo.close(); client.close() }
        }
    }

    @Test fun identicalRefreshKeepsTheRevisionChangedContentBumpsIt(): Unit = runBlocking {
        val client = HttpClientFactory(MockEngine { request ->
            if (request.method == HttpMethod.Put) respond("""{"data":{"authorId":"b","isBlocked":true}}""", headers = headers)
            else respond(page(author("a")), headers = headers)
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            repo.refresh().getOrThrow()
            val before = repo.visibility.value
            // A reconciliation refresh with the same list must not invalidate consumers.
            repo.refresh().getOrThrow()
            assertEquals(before, repo.visibility.value)
            // A real content change does.
            repo.setBlocked("b", null, "Author b", null, true).getOrThrow()
            assertEquals(setOf("a", "b"), repo.visibility.value.blockedIds)
            assertTrue(repo.visibility.value.revision > before.revision)
        } finally { repo.close(); client.close() }
    }

    @Test fun failedMutationAndFailedReconciliationNeverHideAnUnconfirmedAuthor(): Unit = runBlocking {
        var fail = false
        val client = HttpClientFactory(MockEngine {
            if (fail) respond("{}", HttpStatusCode.ServiceUnavailable, headers)
            else respond(page(author("existing")), headers = headers)
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            repo.refresh().getOrThrow(); fail = true
            assertTrue(repo.setBlocked("new", null, "New", null, true).isFailure)
            assertEquals(setOf("existing"), repo.visibility.value.blockedIds)
            assertFalse(repo.visibility.value.hides("new", null))
            assertTrue(repo.refresh().isFailure)
            assertEquals(setOf("existing"), repo.visibility.value.blockedIds)
        } finally { repo.close(); client.close() }
    }

    @Test fun avatarUrlsOnEveryPageKeepTheirOwnQueryWithoutInheritingListQueryOrFragment(): Unit = runBlocking {
        val cursors = mutableListOf<String?>()
        val client = HttpClientFactory(MockEngine { request ->
            cursors += request.url.parameters["cursor"]
            assertEquals("100", request.url.parameters["pageSize"])
            val items = if (request.url.parameters["cursor"] == null)
                """{"authorId":"plain","userName":"Author","avatarUrl":"/avatars/plain.png"},
                    {"authorId":"relative","userName":"Author","avatarUrl":"/avatars/a.png?size=64"}"""
            else """{"authorId":"absolute","userName":"Author","avatarUrl":"https://cdn.example/avatars/b.png?size=128#portrait"}"""
            respond(page(items, if (cursors.size == 1) "second-page" else null), headers = headers)
        }).api("https://api.example") {
            defaultRequest { url.fragment = "list-only-fragment" }
        }
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            repo.refresh().getOrThrow()
            assertEquals(listOf(null, "second-page"), cursors)
            assertEquals(listOf("https://api.example/avatars/plain.png", "https://api.example/avatars/a.png?size=64",
                "https://cdn.example/avatars/b.png?size=128#portrait"), repo.state.value.items.map { it.avatarUrl })
        } finally { repo.close(); client.close() }
    }

    @Test fun reconcilesTimeoutAfterServerCommittedWithoutDuplicateWrite(): Unit = runBlocking {
        var committed = false; var writes = 0
        val client = HttpClientFactory(MockEngine { request ->
            if (request.method == HttpMethod.Put) { committed = true; writes++; error("Response lost") }
            respond(page(if (committed) author("target") else ""), headers = headers)
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            repo.refresh().getOrThrow()
            repo.setBlocked("target", "target", "Target", null, true).getOrThrow()
            assertEquals(setOf("target"), repo.visibility.value.blockedIds)
            assertEquals(1, writes)
        } finally { repo.close(); client.close() }
    }

    @Test fun accountSwitchDiscardsLateMutationAndNeverInheritsBlocks(): Unit = runBlocking {
        val started = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val account = FakeAccount()
        val client = HttpClientFactory(MockEngine { request ->
            if (request.method == HttpMethod.Put) {
                started.complete(Unit); release.await()
                respond("""{"data":{"authorId":"target","isBlocked":true}}""", headers = headers)
            } else respond(page(), headers = headers)
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, account, scope())
        try {
            repo.refresh().getOrThrow()
            val write = async { repo.setBlocked("target", "target", "Target", null, true) }
            started.await(); account.switchTo("b")
            release.complete(Unit)
            assertFailsWith<CancellationException> { write.await() }
            repo.refresh().getOrThrow()
            assertTrue(repo.visibility.value.blockedIds.isEmpty())
        } finally { release.complete(Unit); repo.close(); client.close() }
    }

    @Test fun incompleteOrInconsistentPagesNeverPublishPartialBlockList(): Unit = runBlocking {
        val client = HttpClientFactory(MockEngine { request ->
            respond(if (request.url.parameters["cursor"] == null) page(author("a"), "next", "one")
                else page(author("b"), revision = "two"), headers = headers)
        }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(), scope())
        try {
            assertTrue(repo.refresh().isFailure)
            assertNotNull(repo.state.value.error)
            assertFalse(repo.state.value.ready)
            assertTrue(repo.state.value.items.isEmpty())
            assertTrue(repo.visibility.value.blockedIds.isEmpty())
        } finally { repo.close(); client.close() }
    }

    @Test fun guestsCannotWriteAndDoNotLoadPersonalBlocks(): Unit = runBlocking {
        val client = HttpClientFactory(MockEngine { error("Guest request") }).api("https://api.example")
        val repo = AuthorBlockRepositoryImpl(client, FakeAccount(null), scope())
        try {
            assertTrue(repo.setBlocked("target", null, "Target", null, true).isFailure)
            assertTrue(repo.visibility.value.blockedIds.isEmpty())
        } finally { repo.close(); client.close() }
    }
}

internal class FakeAccount(initial: String? = "a") : AuthorBlockingAccount {
    private val state = MutableStateFlow(initial)
    override fun current() = state.value
    override val changes: Flow<String?> = state
    fun switchTo(key: String?) { state.value = key }
}
