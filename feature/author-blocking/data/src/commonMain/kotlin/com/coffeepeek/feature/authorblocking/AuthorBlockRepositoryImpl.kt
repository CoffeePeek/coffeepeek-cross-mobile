package com.coffeepeek.feature.authorblocking.data

import com.coffeepeek.feature.authorblocking.api.AuthorBlockingAccount
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.authorblocking.api.AuthorVisibilitySnapshot
import com.coffeepeek.feature.authorblocking.domain.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

internal class AuthorBlockRepositoryImpl(
    private val client: HttpClient,
    private val accounts: AuthorBlockingAccount,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : AuthorBlockRepository, AuthorVisibility, AutoCloseable {
    private val lock = Mutex()
    private val epoch = MutableStateFlow(0L)
    private var account = accounts.current()
    private val _state = MutableStateFlow(AuthorBlocksState(signedIn = account != null, ready = account == null))
    override val state = _state.asStateFlow()
    private val _visibility = MutableStateFlow(AuthorVisibilitySnapshot())
    override val visibility = _visibility.asStateFlow()

    init {
        scope.launch {
            accounts.changes.distinctUntilChanged().collectLatest { current ->
                val generation = epoch.updateAndGet { it + 1 }
                account = current
                _state.value = AuthorBlocksState(signedIn = current != null, ready = current == null, sessionVersion = generation)
                publish(emptyList(), generation)
            }
        }
    }

    private fun requireCurrent(generation: Long) {
        if (epoch.value != generation || account != accounts.current()) throw CancellationException("Account changed")
    }

    override suspend fun refresh(): Result<Unit> = attempt {
        val generation = epoch.value
        lock.withLock {
            requireCurrent(generation)
            if (account == null) return@withLock
            _state.update { if (it.sessionVersion == generation) it.copy(loading = true, error = null) else it }
            try {
                val items = readAll()
                requireCurrent(generation)
                replace(items, generation)
            } catch (cancelled: CancellationException) {
                _state.update { if (it.sessionVersion == generation) it.copy(loading = false) else it }
                throw cancelled
            } catch (e: Exception) {
                requireCurrent(generation)
                _state.update { if (it.sessionVersion == generation) it.copy(loading = false, error = "Couldn’t load blocked authors. Please try again.") else it }
                throw e
            }
        }
    }

    override suspend fun setBlocked(id: String?, slug: String?, name: String, avatarUrl: String?, blocked: Boolean): Result<Unit> = attempt {
        val generation = epoch.value
        lock.withLock {
            requireCurrent(generation)
            check(account != null) { "Sign in to your account" }
            // The first change also has to load the list, but consumers must see one new revision, not two.
            val firstLoad = !state.value.ready
            var items = if (firstLoad) readAll() else state.value.items
            requireCurrent(generation)
            val authorId = id?.takeIf(String::isNotBlank) ?: resolveId(slug)
            requireCurrent(generation)
            var confirmed = false
            try {
                val response = if (blocked) client.put("/api/v1/me/blocks") {
                    expectSuccess = false
                    url { appendPathSegments(authorId, encodeSlash = true) }
                    header(HttpHeaders.CacheControl, "no-store")
                } else client.delete("/api/v1/me/blocks") {
                    expectSuccess = false
                    url { appendPathSegments(authorId, encodeSlash = true) }
                    header(HttpHeaders.CacheControl, "no-store")
                }
                response.requireSuccess()
                val result = response.body<Envelope<BlockStateDto>>().value()
                check(result.authorId == authorId && result.isBlocked == blocked)
                confirmed = true
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (failure: Exception) {
                // A timeout can happen after the server committed. Reconcile before offering retry.
                val actual = try { readAll() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
                requireCurrent(generation)
                if (actual != null) {
                    items = actual
                    confirmed = actual.any { it.id == authorId } == blocked
                    if (!confirmed) replace(actual, generation)
                }
                if (!confirmed) throw failure
            }
            requireCurrent(generation)
            val updated = items.filterNot { it.id == authorId }
            // Publish immediately only after a server acknowledgement or successful reconciliation.
            replace(if (blocked) listOf(BlockedAuthor(authorId, name, slug, avatarUrl)) + updated else updated,
                generation, changed = firstLoad)
        }
    }

    private suspend fun resolveId(slug: String?): String {
        require(!slug.isNullOrBlank()) { "Author unavailable" }
        val response = client.get("/api/Users") {
            expectSuccess = false
            url { appendPathSegments(slug, encodeSlash = true) }
            header(HttpHeaders.CacheControl, "no-store")
        }
        response.requireSuccess()
        return response.body<Envelope<IdentityDto>>().value().authorId?.takeIf(String::isNotBlank)
            ?: error("Update the app after the server update")
    }

    private suspend fun readAll(): List<BlockedAuthor> {
        val items = linkedMapOf<String, BlockedAuthor>()
        val cursors = mutableSetOf<String>()
        var cursor: String? = null
        var revision: String? = null
        do {
            val response = client.get("/api/v1/me/blocks") {
                expectSuccess = false
                header(HttpHeaders.CacheControl, "no-store")
                parameter("pageSize", 100)
                cursor?.let { parameter("cursor", it) }
            }
            response.requireSuccess()
            val page = response.body<Envelope<BlockPageDto>>().value()
            check(revision == null || revision == page.revision) { "The list changed. Load it again." }
            revision = page.revision
            page.items.forEach { dto ->
                check(dto.authorId.isNotBlank())
                items[dto.authorId] = BlockedAuthor(dto.authorId, dto.userName, dto.address?.slug,
                    dto.avatarUrl?.let { avatar -> URLBuilder(response.call.request.url).apply {
                        parameters.clear()
                        fragment = ""
                        takeFrom(avatar)
                    }.buildString() })
            }
            cursor = page.nextCursor
            check(cursor == null || cursors.add(cursor)) { "Invalid server response" }
        } while (cursor != null)
        return items.values.toList()
    }

    private fun replace(items: List<BlockedAuthor>, generation: Long, changed: Boolean = false) {
        _state.update { if (it.sessionVersion == generation && account == accounts.current()) AuthorBlocksState(items, signedIn = true, ready = true, sessionVersion = generation) else it }
        publish(items, generation, changed)
    }

    private fun publish(items: List<BlockedAuthor>, generation: Long, changed: Boolean = false) {
        val ids = items.mapTo(mutableSetOf()) { it.id }
        val slugs = items.mapNotNullTo(mutableSetOf()) { it.slug }
        // An unchanged list must not bump the revision: a periodic refresh (for example the
        // one on every ON_START) would otherwise invalidate every personalized page and wipe
        // the feed the user is looking at, although nothing visible has changed. Consumers
        // key invalidation on the content, not on the revision counter itself. [changed] covers an
        // unblock made before the list was ever published: the visible sets look the same as before.
        _visibility.update { previous ->
            if (_state.value.sessionVersion != generation || account != accounts.current()) previous
            else if (!changed && previous.blockedIds == ids && previous.blockedSlugs == slugs) previous
            else AuthorVisibilitySnapshot(previous.revision + 1, ids, slugs)
        }
    }
    override fun close() { scope.cancel() }
}

private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try { Result.success(block()) }
    catch (cancelled: CancellationException) { throw cancelled } catch (e: Exception) { Result.failure(e) }
private fun HttpResponse.requireSuccess() { check(status.isSuccess()) { "Couldn’t change the block. Please try again." } }
@Serializable private data class Envelope<T>(val data: T? = null, val isSuccess: Boolean = true) {
    fun value(): T = checkNotNull(data.takeIf { isSuccess }) { "Invalid server response" }
}
@Serializable private data class AddressDto(val slug: String? = null)
@Serializable private data class BlockDto(val authorId: String, val userName: String, val avatarUrl: String? = null, val address: AddressDto? = null)
@Serializable private data class BlockPageDto(val items: List<BlockDto>, val nextCursor: String? = null, val revision: String)
@Serializable private data class BlockStateDto(val authorId: String, val isBlocked: Boolean)
@Serializable private data class IdentityDto(val authorId: String? = null)
