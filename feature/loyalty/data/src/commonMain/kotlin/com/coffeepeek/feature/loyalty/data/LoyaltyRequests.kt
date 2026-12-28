@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.ServiceUnavailableException
import com.coffeepeek.core.network.authorizeWhile
import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.loyalty.domain.LoyaltyFailure
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.ContentConvertException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/** Requests of one signed-in account. A late answer for a replaced account is cancelled, never delivered. */
internal class LoyaltyRequests(private val http: HttpClient, private val currentAccount: () -> Pair<String, Long>?) {
    private val owner = currentAccount()

    suspend fun get(path: String): HttpResponse = send(HttpMethod.Get, path) {}

    suspend fun post(path: String, body: Any? = null): HttpResponse = send(HttpMethod.Post, path) {
        contentType(ContentType.Application.Json)
        if (body != null) setBody(body)
    }

    private suspend fun send(verb: HttpMethod, path: String, content: HttpRequestBuilder.() -> Unit) =
        http.request("/api/loyalty/$path") {
            method = verb
            expectSuccess = false
            authorizeWhile { owner != null && owner == currentAccount() }
            header(HttpHeaders.CacheControl, "no-cache, no-store")
            content()
        }

    suspend fun <T> result(block: suspend () -> T): Result<T> {
        requireCurrent()
        val result = requestResult(block)
        requireCurrent()
        return result.fold({ Result.success(it) }, { Result.failure(it.asLoyaltyFailure()) })
    }

    private fun requireCurrent() {
        if (owner == null || owner != currentAccount()) throw CancellationException("Loyalty account changed")
    }
}

internal suspend inline fun <reified T> HttpResponse.loyaltyData(): T {
    if (status != HttpStatusCode.OK) throw LoyaltyFailure(problem(), undecided = status.value >= 500)
    return envelopeData<T> { LoyaltyFailure(LoyaltyProblem.Unavailable) }
}

private suspend fun HttpResponse.problem(): LoyaltyProblem = when (status) {
    HttpStatusCode.TooManyRequests -> LoyaltyProblem.TooManyRequests
    HttpStatusCode.NotFound, HttpStatusCode.Forbidden, HttpStatusCode.Unauthorized -> LoyaltyProblem.NoAccess
    else -> PROBLEMS[errorCode()] ?: LoyaltyProblem.Unavailable
}

private suspend fun HttpResponse.errorCode(): String? = try {
    body<ErrorWire>().errorCode
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

/** Without an answer the server may still have finished, so the caller has to repeat the same request. */
private fun Throwable.asLoyaltyFailure(): LoyaltyFailure = when (this) {
    is LoyaltyFailure -> this
    is ServiceUnavailableException -> LoyaltyFailure(LoyaltyProblem.Unavailable, undecided = true, this)
    is IllegalArgumentException, is IllegalStateException, is ContentConvertException -> LoyaltyFailure(LoyaltyProblem.Unavailable, undecided = true, this)
    else -> LoyaltyFailure(LoyaltyProblem.NoConnection, undecided = true, this)
}

private val PROBLEMS = mapOf(
    "QR_EXPIRED" to LoyaltyProblem.CodeExpired,
    "INVALID_QR" to LoyaltyProblem.WrongQr,
    "PRINTED_QR_OFF" to LoyaltyProblem.PrintedQrOff,
    "STAMP_LIMIT" to LoyaltyProblem.LimitActive,
    "PROGRAM_PAUSED" to LoyaltyProblem.Paused,
    "DRINK_NOT_ELIGIBLE" to LoyaltyProblem.DrinkNotEligible,
    "INVITATION_UNAVAILABLE" to LoyaltyProblem.InvitationUnavailable,
)

@Serializable private class ErrorWire(@JsonNames("ErrorCode") val errorCode: String? = null)
