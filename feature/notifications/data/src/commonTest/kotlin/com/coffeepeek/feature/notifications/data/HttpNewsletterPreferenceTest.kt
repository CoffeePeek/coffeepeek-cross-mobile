package com.coffeepeek.feature.notifications.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.notifications.domain.NewsletterPreference
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class HttpNewsletterPreferenceTest {
    @Test fun viewOnlyReadsAndExplicitChoiceWrites() = runTest {
        val calls = mutableListOf<HttpMethod>()
        val client = HttpClientFactory(MockEngine { request ->
            assertEquals("/api/v1/me/notifications/newsletter", request.url.encodedPath)
            calls += request.method
            val response = if (request.method == HttpMethod.Get) {
                """{"enabled":true,"status":"pending_confirmation","revision":"r1"}"""
            } else {
                assertEquals(HttpMethod.Put, request.method)
                assertEquals("""{"enabled":false,"revision":"r1"}""", (request.body as TextContent).text)
                """{"enabled":false,"status":"unsubscribed","revision":"r2"}"""
            }
            respond(response, headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }).api("https://api.example")
        try {
            val repository = HttpNotificationRepository(client)
            assertEquals(NewsletterPreference(NewsletterPreference.Status.PendingConfirmation, "r1"), repository.newsletterPreference { true })
            assertEquals(listOf(HttpMethod.Get), calls)
            assertEquals(NewsletterPreference(NewsletterPreference.Status.Unsubscribed, "r2"), repository.setNewsletterEnabled(false, "r1") { true })
            assertEquals(listOf(HttpMethod.Get, HttpMethod.Put), calls)
        } finally { client.close() }
    }

    @Test fun unknownSubscriptionStatusFailsClosed() = runTest {
        val client = HttpClientFactory(MockEngine {
            respond("""{"enabled":true,"status":"unknown","revision":"r1"}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }).api("https://api.example")
        try {
            assertFails { HttpNotificationRepository(client).newsletterPreference { true } }
        } finally { client.close() }
    }
}
