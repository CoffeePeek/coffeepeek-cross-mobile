package com.coffeepeek.core.network

import com.coffeepeek.core.network.CurlInterceptor.asCurlString
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CurlInterceptorTest {
    @Test fun attributionBodyAndCapabilityNeverReachDebugLogs() {
        val request = HttpRequestBuilder().apply {
            url("https://api.example.test/api/v1/attribution/touches")
            headers.append("X-Attribution-Observer", "private-observer")
            setBody(TextContent("""{"receipt":"private-receipt","context":{"sdkDistinctId":"private-account"}}""", ContentType.Application.Json))
        }
        val curl = request.asCurlString()
        listOf("private-observer", "private-receipt", "private-account").forEach { assertFalse(curl.contains(it)) }
        assertTrue(curl.contains("<redacted>"))
    }

    @Test fun loyaltyQuoteOmitsEveryFieldIncludingThePresentationQr() {
        val request = HttpRequestBuilder().apply {
            url("https://api.example.test/api/loyalty/work/orders/quotes")
            setBody(TextContent("""{"presentationToken":"qr-safe","clientOrderId":"order-safe"}""", ContentType.Application.Json))
        }
        val curl = request.asCurlString()
        assertFalse(curl.contains("qr-safe"))
        assertFalse(curl.contains("order-safe"))
        assertTrue(curl.contains("<redacted>"))
    }

    @Test fun loyaltyPresentationRequestsNeverLogMemberOrQrDetails() {
        for (path in listOf("presentations", "work/presentations/resolve")) {
            val request = HttpRequestBuilder().apply {
                url("https://api.example.test/api/loyalty/$path")
                setBody(TextContent("""{"membershipId":"private-member","token":"private-code"}""", ContentType.Application.Json))
            }
            val curl = request.asCurlString()
            assertFalse(curl.contains("private-member"))
            assertFalse(curl.contains("private-code"))
            assertTrue(curl.contains("<redacted>"))
        }
    }

    @Test fun omitsQueryFragmentAndUserinfo() {
        val request = HttpRequestBuilder().apply {
            url("https://secret-user:secret-pass@example.com/photo?signature=signed-secret&token=query-secret#fragment-secret")
        }
        val curl = request.asCurlString()
        listOf("secret-user", "secret-pass", "signed-secret", "query-secret", "fragment-secret").forEach {
            assertFalse(curl.contains(it), curl)
        }
        assertTrue(curl.contains("example.com:443/photo"))
    }

    @Test
    fun redactsTokensAndPasswordsIncludingEscapedQuotes() {
        val request = HttpRequestBuilder().apply {
            setBody(TextContent(
                """{"token":"reset-secret","refreshToken":"refresh-secret","newPassword":"prefix\"secret-tail","currentPassword":"old-secret","email":"user@example.com"}""",
                ContentType.Application.Json,
            ))
        }
        val curl = request.asCurlString()
        listOf("reset-secret", "refresh-secret", "prefix", "secret-tail", "old-secret").forEach { assertFalse(curl.contains(it)) }
        assertTrue(curl.contains("user@example.com"))
    }
}
