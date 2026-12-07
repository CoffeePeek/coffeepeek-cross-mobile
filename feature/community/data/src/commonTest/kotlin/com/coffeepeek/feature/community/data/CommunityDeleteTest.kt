package com.coffeepeek.feature.community.data

import com.coffeepeek.core.network.HttpClientFactory
import com.coffeepeek.feature.community.data.repository.createCommunityRepository
import com.coffeepeek.feature.community.domain.model.CommunityFailure
import com.coffeepeek.feature.community.domain.model.FailureKind
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CommunityDeleteTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun repository(engine: MockEngine) = createCommunityRepository(
        HttpClientFactory(engine).api("https://api.example"), "https://api.example/",
    )

    @Test fun deleteUsesTheUnifiedRouteWithoutABodyAndAcceptsNullData() = runBlocking {
        val paths = mutableListOf<String>()
        val repo = repository(MockEngine { request ->
            assertEquals(HttpMethod.Delete, request.method)
            assertEquals(0, request.body.toByteArray().size)
            paths += request.url.encodedPath
            respond("""{"isSuccess":true,"data":null}""", headers = json)
        })
        repo.delete("shop-check-in").getOrThrow()
        repo.delete("home-check-in").getOrThrow()
        repo.delete("../mine").getOrThrow()
        assertEquals(listOf("shop-check-in", "home-check-in", "..%2Fmine")
            .map { "/api/v1/check-ins/$it" }, paths)
    }

    @Test fun aSuccessfulDeleteEnvelopeMayOmitData() = runBlocking {
        val repo = repository(MockEngine { respond("""{"isSuccess":true}""", headers = json) })
        assertEquals(Unit, repo.delete("own").getOrThrow())
    }

    @Test fun anHttp200DoesNotTurnARejectedEnvelopeIntoSuccessfulDeletion() = runBlocking {
        val repo = repository(MockEngine {
            respond("""{"isSuccess":false,"message":"Cannot delete"}""", headers = json)
        })
        val error = assertIs<CommunityFailure>(repo.delete("own").exceptionOrNull())
        assertEquals(FailureKind.Other, error.kind)
        assertEquals("Cannot delete", error.serverMessage)
        assertTrue(repository(MockEngine { respond("{}", headers = json) }).delete("own").isFailure)
    }

    @Test fun refusedDeletesKeepTheFailureKindAndServerMessage() = runBlocking {
        val statuses = mapOf(HttpStatusCode.Unauthorized to FailureKind.SignInRequired,
            HttpStatusCode.Forbidden to FailureKind.Forbidden, HttpStatusCode.NotFound to FailureKind.NotFound,
            HttpStatusCode.InternalServerError to FailureKind.Other)
        for ((status, kind) in statuses) {
            val repo = repository(MockEngine {
                respond("""{"isSuccess":false,"message":"Denied"}""", status, json)
            })
            val error = assertIs<CommunityFailure>(repo.delete("own").exceptionOrNull())
            assertEquals(kind, error.kind)
            assertEquals("Denied", error.serverMessage)
        }
    }

    @Test fun aBlankIdSendsNoRequest() = runBlocking {
        var requests = 0
        val repo = repository(MockEngine {
            requests++
            respond("""{"isSuccess":true}""", headers = json)
        })
        for (id in listOf("", " ", "\n")) assertIs<IllegalArgumentException>(repo.delete(id).exceptionOrNull())
        assertEquals(0, requests)
    }

    @Test fun cancellationEscapesAndTransportErrorsRemainResults() = runBlocking<Unit> {
        val cancellation = CancellationException("cancelled")
        val cancelled = repository(MockEngine { throw cancellation })
        assertFailsWith<CancellationException> { cancelled.delete("own") }
        val offline = repository(MockEngine { throw IllegalStateException("offline") })
        assertIs<IllegalStateException>(offline.delete("own").exceptionOrNull())
    }
}
