package com.coffeepeek.feature.auth.data

import com.coffeepeek.feature.auth.domain.AppleSignInChallenge
import com.coffeepeek.core.network.HttpStatusFailure
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import io.ktor.serialization.ContentConvertException
import kotlin.time.Instant

/** Apple keeps the existing nonce/state wire contract and ASI diagnostics; tokens never escape data. */
internal class AppleAuthBackend(private val client: HttpClient) {
    suspend fun challenge(): AppleSignInChallenge {
        val response = client.post("/api/tokens/apple/challenge")
        val envelope = response.body<Envelope<AppleChallengeDto>>()
        val data = envelope.data
        if (!response.status.isSuccess() || !envelope.isSuccess || data == null || data.challengeId.isBlank() || data.nonce.isBlank())
            throw AuthApiException(envelope.message)
        return AppleSignInChallenge(data.challengeId, data.nonce)
    }

    suspend fun signIn(challengeId: String, idToken: String, analyticsEnabled: Boolean? = null): TokensDto {
        val response = loginResponse(AppleLoginRequest(challengeId, idToken, analyticsEnabled))
        val envelope = try { response.body<Envelope<AppleTokensDto>>() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: ContentConvertException) { null }
        catch (_: NoTransformationFoundException) { null }
        if (!response.status.isSuccess()) throw AuthApiException("${envelope?.message.orEmpty()} [ASI-H${response.status.value}]", response.status.value)
        if (envelope == null) throw AuthApiException("Invalid Apple response [ASI-R]")
        if (!envelope.isSuccess) throw AuthApiException("${envelope.message.orEmpty()} [ASI-A]")
        val data = envelope.data ?: throw AuthApiException("Missing Apple session [ASI-I]")
        val access = data.accessToken?.takeIf(String::isNotBlank)
        val refresh = data.refreshToken?.takeIf(String::isNotBlank)
        if (access == null || refresh == null) throw AuthApiException("Missing Apple session [ASI-I]")
        return TokensDto(access, refresh, data.accessTokenExpiresAt, data.refreshTokenExpiresAt, data.accountCreated)
    }

    private suspend fun loginResponse(request: AppleLoginRequest): HttpResponse = try {
        client.post("/api/tokens/apple/login") {
            expectSuccess = false
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        val status = (failure as? HttpStatusFailure)?.statusCode ?: (failure as? ResponseException)?.response?.status?.value
        if (status != null && status in 400..599) throw AuthApiException("${failure.message.orEmpty()} [ASI-H$status]", status)
        throw failure
    }
}

@Serializable
private data class AppleChallengeDto(val challengeId: String, val nonce: String)

@Serializable
private data class AppleLoginRequest(val challengeId: String, val idToken: String, val analyticsEnabled: Boolean? = null) {
    override fun toString(): String = "AppleLoginRequest([redacted])"
}

@Serializable
private data class AppleTokensDto(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val accessTokenExpiresAt: Instant? = null,
    val refreshTokenExpiresAt: Instant? = null,
    val accountCreated: Boolean = false,
) {
    override fun toString(): String = "AppleTokensDto([redacted])"
}
