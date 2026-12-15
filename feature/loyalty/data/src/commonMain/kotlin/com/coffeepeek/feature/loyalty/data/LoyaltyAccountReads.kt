package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.authorizeWhile
import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.loyalty.domain.WalletPage
import com.coffeepeek.feature.loyalty.domain.WalletRepository
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** One instance per login. Never let a screen reuse its old cursor after an account switch. */
class LoyaltyAccountReads(
    private val authenticatedClient: HttpClient,
    private val currentAccount: () -> Pair<String, Long>?,
) : WalletRepository, WorkAccessRepository {
    private val owner = currentAccount()

    override suspend fun page(cursor: String?): Result<WalletPage> = read {
        val response = authenticatedClient.get("/api/loyalty/me/wallet") {
            authorizeWhile { owner == currentAccount() }
            header(HttpHeaders.CacheControl, "no-cache, no-store")
            if (cursor != null) parameter("cursor", cursor)
        }
        response.payload<WalletDto>().toDomain()
    }

    override suspend fun currentPoints(): Result<List<WorkAccess>> = read {
        val response = authenticatedClient.get("/api/loyalty/work/access") {
            authorizeWhile { owner == currentAccount() }
            header(HttpHeaders.CacheControl, "no-cache, no-store")
        }
        response.payload<List<WorkPointDto>>().map { it.toDomain() }
    }

    private suspend fun <T> read(block: suspend () -> T): Result<T> {
        ensureCurrent()
        if (owner == null || owner.first.isBlank()) return Result.failure(LoyaltyReadFailure())
        val result = requestResult(block)
        ensureCurrent()
        return if (result.isSuccess) result else Result.failure(LoyaltyReadFailure())
    }

    private suspend fun ensureCurrent() {
        currentCoroutineContext().ensureActive()
        if (owner != currentAccount()) throw CancellationException("Session changed")
    }

    private suspend inline fun <reified T> HttpResponse.payload(): T {
        if (status != HttpStatusCode.OK) throw LoyaltyReadFailure()
        return envelopeData<T> { LoyaltyReadFailure() }
    }
}

private class LoyaltyReadFailure : Exception("Loyalty data unavailable")
