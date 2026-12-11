package com.coffeepeek.feature.discovery.data.backend

import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailure
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailureKind
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

private const val EDITORIAL_PATH = "/api/v1/editorial-collections"

internal class EditorialCollectionsBackend(private val client: HttpClient, private val baseUrl: String) {
    suspend fun collections(city: String?, locale: String, cursor: String?, limit: Int): EditorialPageDto<EditorialCollectionDto> =
        read(EDITORIAL_PATH, locale, cursor, limit, city)

    suspend fun detail(slug: String, locale: String, limit: Int): EditorialCollectionDto =
        read("$EDITORIAL_PATH/$slug", locale, null, limit)

    suspend fun items(slug: String, locale: String, cursor: String, limit: Int): EditorialPageDto<EditorialPlaceDto> =
        read("$EDITORIAL_PATH/$slug/items", locale, cursor, limit)

    private suspend inline fun <reified T> read(
        path: String, locale: String, cursor: String?, limit: Int, city: String? = null,
    ): T {
        val response = client.get(baseUrl.trimEnd('/') + path) {
            expectSuccess = false
            header(HttpHeaders.CacheControl, "no-cache, no-store")
            parameter("locale", locale)
            parameter("limit", limit)
            cursor?.let { parameter("cursor", it) }
            city?.let { parameter("citySlug", it) }
            if (path == EDITORIAL_PATH) parameter("includeGlobal", true)
        }
        response.requireEditorialSuccess()
        return response.envelopeData { EditorialCollectionFailure(EditorialCollectionFailureKind.Other, it) }
    }
}

private suspend fun HttpResponse.requireEditorialSuccess() {
    if (status.isSuccess()) return
    val error = editorialError()
    val kind = when {
        status == HttpStatusCode.NotFound -> EditorialCollectionFailureKind.Unavailable
        status == HttpStatusCode.BadRequest && error?.errorCode == "INVALID_CURSOR" -> EditorialCollectionFailureKind.InvalidCursor
        else -> EditorialCollectionFailureKind.Other
    }
    throw EditorialCollectionFailure(kind, error?.message)
}

private suspend fun HttpResponse.editorialError(): EditorialErrorDto? = try {
    body<EditorialErrorDto>()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
