package com.coffeepeek.admin.di.shop

import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.shop.domain.model.ShopCheckInCreateInput
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch
import kotlin.concurrent.Volatile

/** A modal lease, not a token snapshot: same-account token renewal stays valid. */
internal class ShopCheckInSession(
    private val sessions: SessionReader,
    private val repository: ShopCheckInRepository,
    private val onCheckInCreated: (shopSlug: String) -> Unit = {},
) : ShopCheckInRepository {
    val userId = sessions.peekSession()?.userId
    private val generation = sessions.accountGeneration()
    @Volatile private var revoked = false

    fun isCurrent(session: Session? = sessions.peekSession()): Boolean =
        !revoked && !userId.isNullOrBlank() && session?.userId == userId && sessions.isActiveSession(session) &&
            sessions.accountGeneration() == generation

    fun revoke() { revoked = true }

    override suspend fun getDrinkOptions() = withSession { repository.getDrinkOptions() }
    override suspend fun create(input: ShopCheckInCreateInput) =
        withSession { repository.create(input) }.onSuccess { onCheckInCreated(input.shopSlug) }

    private suspend fun <T> withSession(block: suspend () -> T): T = coroutineScope {
        ensureCurrent()
        val operation = async(start = CoroutineStart.LAZY) {
            ensureCurrent()
            block().also { ensureCurrent() }
        }
        val observer = launch(start = CoroutineStart.UNDISPATCHED) {
            sessions.observeSession().catch { error ->
                if (error is CancellationException) throw error
                revoke()
                operation.cancel(CancellationException("Could not observe check-in session", error))
            }.collect { session ->
                if (!isCurrent(session)) {
                    revoke()
                    operation.cancel(CancellationException("Check-in session ended"))
                }
            }
        }
        try { operation.await() } finally { observer.cancel() }
    }

    private fun ensureCurrent() {
        if (!isCurrent()) {
            revoke()
            throw CancellationException("Check-in session ended")
        }
    }
}
