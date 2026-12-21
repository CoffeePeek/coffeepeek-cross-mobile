package com.coffeepeek.feature.notifications.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.notifications.domain.StreakRegistration
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.*

class HttpStreakNotificationTest {
    @Test fun registrationUsesExistingDeviceEndpointAndActivityTokens() = runTest {
        val client = HttpClientFactory(MockEngine { request ->
            assertEquals(HttpMethod.Put, request.method)
            assertEquals("/api/v1/me/notifications/devices/device", request.url.encodedPath)
            val data = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            assertEquals("fcm", data.getValue("token").jsonPrimitive.content)
            val streak = data.getValue("streak").jsonObject
            assertEquals("Europe/Minsk", streak.getValue("timeZone").jsonPrimitive.content)
            assertEquals("abcdef", streak.getValue("pushToStartToken").jsonPrimitive.content)
            assertEquals("123456", streak.getValue("activityToken").jsonPrimitive.content)
            respond("", HttpStatusCode.NoContent)
        }).api("https://api.example")
        try {
            HttpNotificationRepository(client).registerStreak("device", "fcm",
                StreakRegistration("ios", "Europe/Minsk", "ru", "abcdef", "123456", "2026-12-21")) { true }
        } finally { client.close() }
    }

    @Test fun readsAuthoritativeStreakForDeviceCalendar() = runTest {
        val client = HttpClientFactory(MockEngine { request ->
            assertEquals("/api/v1/me/notifications/streak", request.url.encodedPath)
            assertEquals("Europe/Minsk", request.url.parameters["timeZone"])
            respond("""{"days":3,"checkedInToday":false,"localDate":"2026-12-21","deadlineUnixSeconds":1797897600}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }).api("https://api.example")
        try {
            val result = HttpNotificationRepository(client).streak("Europe/Minsk") { true }
            assertEquals(3, result.days)
            assertFalse(result.checkedInToday)
            assertEquals("2026-12-21", result.localDate)
        } finally { client.close() }
    }
}
