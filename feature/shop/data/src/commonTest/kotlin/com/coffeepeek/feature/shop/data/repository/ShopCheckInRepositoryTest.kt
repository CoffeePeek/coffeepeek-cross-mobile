package com.coffeepeek.feature.shop.data.repository

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.shop.domain.model.ShopCheckInCreateInput
import com.coffeepeek.feature.shop.domain.model.ShopCheckInPhoto
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.model.ShopCheckInVisibility
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInCreationUnconfirmed
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInLimit
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInRejection
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInPhotoUploadFailure

class ShopCheckInRepositoryTest {
    @Test fun uploadsOnlyGalleryPhotosAndNeverSendsRetiredDrinkPhotoField() = runBlocking {
        val original = byteArrayOf(1, 2, 3)
        var reservations = 0
        var uploads = 0
        var writes = 0
        val apiEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/Photos/check-in" -> {
                    reservations++
                    val photos = Json.parseToJsonElement((request.body as TextContent).text).jsonArray
                    assertEquals(1, photos.size)
                    assertEquals(JsonPrimitive("visit.jpg"), photos.single().jsonObject["fileName"])
                    respond("""{"isSuccess":true,"data":[{"uploadUrl":"https://uploads.example.com/photo","storageKey":"original"}]}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
                else -> {
                    assertEquals("/api/v1/check-ins", request.url.encodedPath)
                    writes++
                    val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    assertFalse("drinkPhoto" in body)
                    assertEquals(JsonPrimitive("original"), body["photos"]!!.jsonArray.single().jsonObject["storageKey"])
                    respond("""{"isSuccess":true,"data":{"id":"created"}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            }
        }
        val uploadEngine = MockEngine { request ->
            uploads++
            assertTrue(original.contentEquals((request.body as io.ktor.http.content.OutgoingContent.ByteArrayContent).bytes()))
            respond("")
        }
        val api = HttpClientFactory(apiEngine).api("https://example.com")
        val upload = HttpClientFactory(uploadEngine).upload()
        try {
            createShopCheckInRepository(api, upload).create(validInput().copy(
                photos = listOf(ShopCheckInPhoto(original, "visit.jpg")))).getOrThrow()
            assertEquals(1, reservations)
            assertEquals(1, uploads)
            assertEquals(1, writes)
        } finally { api.close(); upload.close(); apiEngine.close(); uploadEngine.close() }
    }

    @Test fun failedReservationAndBlankStorageKeyNeverSendImageBytesOrCreateCheckIn() = runBlocking {
        for ((status, key) in listOf(HttpStatusCode.Forbidden to "reserved", HttpStatusCode.OK to " ")) {
            val apiEngine = MockEngine { request ->
                assertEquals("/api/Photos/check-in", request.url.encodedPath)
                respond("""{"isSuccess":true,"data":[{"uploadUrl":"https://uploads.example.com/photo","storageKey":"$key"}]}""",
                    status = status, headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
            val uploadEngine = MockEngine { error("Rejected reservation must not upload bytes") }
            val api = HttpClientFactory(apiEngine).api("https://example.com") { expectSuccess = false }
            val upload = HttpClientFactory(uploadEngine).upload { expectSuccess = false }
            try {
                val result = createShopCheckInRepository(api, upload).create(validInput().copy(
                    photos = listOf(ShopCheckInPhoto(byteArrayOf(1), "visit.jpg"))))
                assertIs<ShopCheckInPhotoUploadFailure>(result.exceptionOrNull())
            } finally { api.close(); upload.close(); apiEngine.close(); uploadEngine.close() }
        }
    }

    @Test fun aRepeatedDrinkSlugInTheCatalogIsKeptOnce() = runBlocking {
        val apiEngine = MockEngine {
            respond("""{"isSuccess":true,"data":[{"slug":"filter","nameRu":"Фильтр","nameEn":"Filter"},{"slug":"espresso","nameRu":"Эспрессо","nameEn":"Espresso"},{"slug":"filter","nameRu":"Фильтр 2","nameEn":"Filter 2"}]}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val uploadEngine = MockEngine { error("No upload expected") }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            val drinks = createShopCheckInRepository(apiClient, uploadClient).getDrinkOptions().getOrThrow()
            assertEquals(listOf("filter", "espresso"), drinks.map { it.slug })
            assertEquals("Фильтр", drinks.first().nameRu)
        } finally {
            apiClient.close(); uploadClient.close(); apiEngine.close(); uploadEngine.close()
        }
    }

    @Test fun loadsConsumedDrinksFromCurrentCatalogEndpoint() = runBlocking {
        val apiEngine = MockEngine { request ->
            assertEquals("/api/catalogs/drinks", request.url.encodedPath)
            respond("""{"isSuccess":true,"data":[{"slug":"filter","nameRu":"Фильтр","nameEn":"Filter","category":{"id":1}}]}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val uploadEngine = MockEngine { error("No upload expected") }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            val drinks = createShopCheckInRepository(apiClient, uploadClient).getDrinkOptions().getOrThrow()
            assertEquals("filter", drinks.single().slug)
            assertEquals("Фильтр", drinks.single().nameRu)
        } finally {
            apiClient.close()
            uploadClient.close()
            apiEngine.close()
            uploadEngine.close()
        }
    }

    @Test fun privateCheckInUsesCurrentV1FieldsAndRequiresConfirmedCreation() = runBlocking {
        val apiEngine = MockEngine { request ->
            assertEquals("/api/v1/check-ins", request.url.encodedPath)
            assertEquals("POST", request.method.value)
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            assertEquals(JsonPrimitive("shop-1"), body["coffeeShopSlug"])
            assertEquals(JsonPrimitive("A visit"), body["text"])
            assertEquals(JsonPrimitive("Private"), body["visibility"])
            assertEquals(JsonPrimitive(4), body["rating"]!!.jsonObject["coffee"])
            assertEquals(emptyList(), body["photos"]!!.jsonArray.toList())
            for (obsolete in listOf("shop", "shopId", "isPublic", "note", "header")) {
                assertFalse(obsolete in body, obsolete)
            }
            respond("""{"isSuccess":true,"data":{"id":"visit-1"}}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val uploadEngine = MockEngine { error("No upload expected") }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            assertTrue(createShopCheckInRepository(apiClient, uploadClient).create(
                validInput().copy(visibility = ShopCheckInVisibility.Private)).isSuccess)
        } finally {
            apiClient.close()
            uploadClient.close()
            apiEngine.close()
            uploadEngine.close()
        }
    }

    @Test fun publicCheckInUploadsPhotoBeforeSubmission() = runBlocking {
        val steps = mutableListOf<String>()
        val apiEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/Photos/check-in" -> {
                    steps += "url"
                    respond("""{"isSuccess":true,"data":[{"uploadUrl":"https://uploads.example.com/photo","storageKey":"check-in/photo"}]}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
                "/api/v1/check-ins" -> {
                    steps += "check-in"
                    val body = (request.body as TextContent).text
                    assertTrue(body.contains("\"storageKey\":\"check-in/photo\""))
                    assertTrue(body.contains("\"drinkSlug\":\"other\""))
                    assertTrue(body.contains("\"customDrinkName\":\"Flat white\""))
                    assertTrue(body.contains("\"text\":\"A good visit\""))
                    assertTrue(body.contains("\"visibility\":\"Public\""))
                    assertTrue(body.contains("\"place\":5"))
                    val photo = Json.parseToJsonElement(body).jsonObject["photos"]!!.jsonArray.single().jsonObject
                    assertEquals(JsonPrimitive(2), photo["size"])
                    assertFalse("sizeBytes" in photo)
                    respond("""{"isSuccess":true,"data":{"id":"visit-1"}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
                else -> error("Unexpected path: ${request.url.encodedPath}")
            }
        }
        val uploadEngine = MockEngine { request ->
            steps += "upload"
            assertEquals("uploads.example.com", request.url.host)
            assertEquals("PUT", request.method.value)
            assertFalse(request.headers.contains(HttpHeaders.Authorization))
            assertFalse(request.headers.contains("x-amz-tagging"))
            respond("")
        }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            val input = ShopCheckInCreateInput(
                shopSlug = "shop-1", visitedAtIso = "2026-10-06T12:00:00Z", visibility = ShopCheckInVisibility.Public,
                drinkSlug = "other", customDrinkName = " Flat white ",
                text = " A good visit ", rating = ShopRating(5, 4, 5),
                photos = listOf(ShopCheckInPhoto(byteArrayOf(1, 2), "visit.jpg")),
            )
            assertEquals("visit-1", createShopCheckInRepository(apiClient, uploadClient).create(input).getOrThrow())
            assertEquals(listOf("url", "upload", "check-in"), steps)
        } finally {
            apiClient.close()
            uploadClient.close()
            apiEngine.close()
            uploadEngine.close()
        }
    }

    @Test fun eachReservationUploadAndCreationFailureStopsThePipelineAndAllowsARetry() = runBlocking {
        val urls = "/api/Photos/check-in"
        val create = "/api/v1/check-ins"
        val json = headersOf(HttpHeaders.ContentType, "application/json")
        val targets = """{"isSuccess":true,"data":[
            {"uploadUrl":"https://uploads.example.com/one","storageKey":"one.jpg"},
            {"uploadUrl":"https://uploads.example.com/two","storageKey":"two.jpg"}]}"""
        for ((stage, expectedPaths) in listOf(
            "urls-http" to listOf(urls), "urls-rejected" to listOf(urls), "urls-count" to listOf(urls),
            "urls-unsafe" to listOf(urls), "upload-one" to listOf(urls, "/one"),
            "upload-two" to listOf(urls, "/one", "/two"), "create" to listOf(urls, "/one", "/two", create),
        )) {
            var fail = true
            val paths = mutableListOf<String>()
            val apiEngine = MockEngine { request ->
                paths += request.url.encodedPath
                when (request.url.encodedPath) {
                    urls -> when {
                        fail && stage == "urls-http" -> respond("", HttpStatusCode.ServiceUnavailable, json)
                        fail && stage == "urls-rejected" -> respond("""{"isSuccess":false,"message":"Photos rejected","data":null}""", headers = json)
                        fail && stage == "urls-count" -> respond("""{"isSuccess":true,"data":[]}""", headers = json)
                        fail && stage == "urls-unsafe" -> respond(targets.replace("https://uploads.example.com/one", "http://127.0.0.1/one"), headers = json)
                        else -> respond(targets, headers = json)
                    }
                    create -> if (fail && stage == "create")
                        respond("""{"isSuccess":false,"message":"Limit reached","data":null}""", HttpStatusCode.TooManyRequests, json)
                    else respond("""{"isSuccess":true,"data":{"id":"created"}}""", headers = json)
                    else -> error("Unexpected path: ${request.url.encodedPath}")
                }
            }
            val uploadEngine = MockEngine { request ->
                val path = request.url.encodedPath
                paths += path
                respond("", if (fail && stage == "upload-${if (path == "/one") "one" else "two"}") HttpStatusCode.Forbidden else HttpStatusCode.OK)
            }
            val api = HttpClientFactory(apiEngine).api("https://example.com")
            val upload = HttpClientFactory(uploadEngine).upload()
            try {
                val repository = createShopCheckInRepository(api, upload)
                val input = validInput().copy(photos = listOf(
                    ShopCheckInPhoto(byteArrayOf(1), "one.jpg"), ShopCheckInPhoto(byteArrayOf(2), "two.jpg")))
                assertTrue(repository.create(input).isFailure, stage)
                assertEquals(expectedPaths, paths, stage)
                fail = false; paths.clear()
                repository.create(input).getOrThrow()
                assertEquals(listOf(urls, "/one", "/two", create), paths, stage)
            } finally { api.close(); upload.close(); apiEngine.close(); uploadEngine.close() }
        }
    }

    @Test fun aRejectedCreateCarriesTheStatusAndOnlyTheServersOwnMessage() = runBlocking {
        val json = headersOf(HttpHeaders.ContentType, "application/json")
        for ((body, expected) in listOf(
            "<html>Error</html>" to null, "" to null,
            """{"isSuccess":false,"message":"Limit reached","data":null}""" to "Limit reached",
            """{"isSuccess":false,"message":"  ","data":null}""" to null,
        )) for (status in listOf(401, 403, 404, 413, 429, 503)) {
            val apiEngine = MockEngine { request ->
                when (request.url.encodedPath) {
                    "/api/v1/check-ins" -> respond(body, HttpStatusCode.fromValue(status), json)
                    else -> error("Unexpected path: ${request.url.encodedPath}")
                }
            }
            val api = HttpClientFactory(apiEngine).api("https://example.com")
            val upload = HttpClientFactory(MockEngine { error("No photos") }).upload()
            try {
                val rejection = assertIs<ShopCheckInRejection>(createShopCheckInRepository(api, upload).create(validInput()).exceptionOrNull(),
                    "$status $body")
                assertEquals(status, rejection.status)
                assertEquals(expected, rejection.serverMessage)
            } finally { api.close(); upload.close(); apiEngine.close() }
        }
    }

    @Test fun theFrequencyRulesAreRecognizedByTheirCodes() = runBlocking {
        for ((code, limit) in listOf("CHECK_IN_TOO_SOON" to ShopCheckInLimit.SameShop,
            "CHECK_IN_DAILY_LIMIT" to ShopCheckInLimit.Daily, "VALIDATION_FAILED" to null)) {
            val api = HttpClientFactory(MockEngine {
                respond("""{"isSuccess":false,"message":"Refused","errorCode":"$code"}""", HttpStatusCode.BadRequest,
                    headersOf(HttpHeaders.ContentType, "application/json"))
            }).api("https://example.com")
            val upload = HttpClientFactory(MockEngine { error("No photos") }).upload()
            try {
                val rejection = assertIs<ShopCheckInRejection>(createShopCheckInRepository(api, upload).create(validInput()).exceptionOrNull())
                assertEquals(limit, rejection.limit, code)
            } finally { api.close(); upload.close() }
        }
    }

    @Test fun invalidInputAndUploadUrlNeverSubmitCheckIn() = runBlocking {
        val paths = mutableListOf<String>()
        val apiEngine = MockEngine { request ->
            paths += request.url.encodedPath
            respond("""{"isSuccess":true,"data":[{"uploadUrl":"http://private/photo","storageKey":"x"}]}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val uploadEngine = MockEngine { error("Upload must not start") }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            val repository = createShopCheckInRepository(apiClient, uploadClient)
            for (input in listOf(validInput().copy(text = "x".repeat(1001)),
                validInput().copy(rating = ShopRating(0, 4, 4)),
                validInput().copy(visitedAtIso = "invalid"))) {
                assertTrue(repository.create(input).isFailure)
            }
            assertTrue(paths.isEmpty())
            assertTrue(repository.create(validInput().copy(
                photos = listOf(ShopCheckInPhoto(byteArrayOf(1), "visit.jpg")))).isFailure)
            assertEquals(listOf("/api/Photos/check-in"), paths)
        } finally {
            apiClient.close()
            uploadClient.close()
            apiEngine.close()
            uploadEngine.close()
        }
    }

    @Test fun unsuccessfulMissingAndMalformedResponsesNeverConfirmCreation() = runBlocking {
        for ((status, body) in listOf(
            HttpStatusCode.Conflict to """{"isSuccess":true,"data":{"id":"visit"}}""",
            HttpStatusCode.OK to """{"isSuccess":false,"message":"Rejected","data":{"id":"visit"}}""",
            HttpStatusCode.OK to "",
            HttpStatusCode.OK to "not-json",
            HttpStatusCode.OK to "{}",
            HttpStatusCode.OK to """{"isSuccess":true,"data":null}""",
            HttpStatusCode.OK to """{"isSuccess":true,"data":{"id":" "}}""",
        )) {
            val apiEngine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
            val uploadEngine = MockEngine { error("No upload expected") }
            val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
            val uploadClient = HttpClientFactory(uploadEngine).upload()
            try {
                val result = createShopCheckInRepository(apiClient, uploadClient).create(validInput())
                assertTrue(result.isFailure, "HTTP ${status.value}: $body")
                if (status == HttpStatusCode.OK && !body.contains("Rejected")) {
                    assertIs<ShopCheckInCreationUnconfirmed>(result.exceptionOrNull())
                }
            } finally {
                apiClient.close(); uploadClient.close(); apiEngine.close(); uploadEngine.close()
            }
        }
    }

    @Test fun serverRejectionMessageIsPreserved() = runBlocking {
        val apiEngine = MockEngine { respond("""{"isSuccess":false,"message":"Creation rejected"}""",
            HttpStatusCode.Forbidden, headersOf(HttpHeaders.ContentType, "application/json")) }
        val uploadEngine = MockEngine { error("No upload expected") }
        val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
        val uploadClient = HttpClientFactory(uploadEngine).upload()
        try {
            val result = createShopCheckInRepository(apiClient, uploadClient).create(validInput())
            assertEquals("Creation rejected", result.exceptionOrNull()?.message)
        } finally {
            apiClient.close(); uploadClient.close(); apiEngine.close(); uploadEngine.close()
        }
    }

    @Test fun connectionFailureIsUnconfirmedAndCancellationPropagates(): Unit = runBlocking {
        for (error in listOf(IllegalStateException("Disconnected"), CancellationException("Cancelled"))) {
            val apiEngine = MockEngine { throw error }
            val uploadEngine = MockEngine { error("No upload expected") }
            val apiClient = HttpClientFactory(apiEngine).api("https://example.com")
            val uploadClient = HttpClientFactory(uploadEngine).upload()
            try {
                val repository = createShopCheckInRepository(apiClient, uploadClient)
                if (error is CancellationException) {
                    assertFailsWith<CancellationException> { repository.create(validInput()) }
                } else {
                    assertIs<ShopCheckInCreationUnconfirmed>(repository.create(validInput()).exceptionOrNull())
                }
            } finally {
                apiClient.close(); uploadClient.close(); apiEngine.close(); uploadEngine.close()
            }
        }
    }

    private fun validInput() = ShopCheckInCreateInput("shop-1", "A visit", ShopRating(4, 4, 4),
        "2026-10-06T12:00:00Z")
}
