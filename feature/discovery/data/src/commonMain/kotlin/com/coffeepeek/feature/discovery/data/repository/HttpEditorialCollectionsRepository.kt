package com.coffeepeek.feature.discovery.data.repository

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.discovery.data.backend.EditorialCollectionsBackend
import com.coffeepeek.feature.discovery.data.mapper.EditorialMediaUrls
import com.coffeepeek.feature.discovery.data.mapper.toEditorialDetail
import com.coffeepeek.feature.discovery.data.mapper.toEditorialPlace
import com.coffeepeek.feature.discovery.data.mapper.toEditorialSummary
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionDetail
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailure
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionFailureKind
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionPlace
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import com.coffeepeek.feature.discovery.domain.model.EditorialPage
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import io.ktor.client.HttpClient

private val editorialSlug = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")

internal class HttpEditorialCollectionsRepository(client: HttpClient, apiBaseUrl: String) : EditorialCollectionsRepository {
    private val urls = EditorialMediaUrls(apiBaseUrl)
    private val backend = EditorialCollectionsBackend(client, apiBaseUrl)

    override suspend fun collections(citySlug: String?, locale: String, cursor: String?, limit: Int): Result<EditorialPage<EditorialCollectionSummary>> = requestResult {
        validate(locale, limit, citySlug)
        val page = backend.collections(citySlug, locale, cursor, limit)
        EditorialPage(page.items.map { it.toEditorialSummary(urls) }, page.nextCursor?.takeIf(String::isNotBlank))
    }

    override suspend fun detail(slug: String, locale: String, limit: Int): Result<EditorialCollectionDetail> = requestResult {
        validate(locale, limit, slug)
        val detail = backend.detail(slug, locale, limit)
        if (detail.slug != slug) throw EditorialCollectionFailure(EditorialCollectionFailureKind.Other, "Unexpected collection identity")
        detail.toEditorialDetail(urls)
    }

    override suspend fun items(slug: String, locale: String, cursor: String, limit: Int): Result<EditorialPage<EditorialCollectionPlace>> = requestResult {
        validate(locale, limit, slug)
        if (cursor.isBlank()) throw EditorialCollectionFailure(EditorialCollectionFailureKind.InvalidCursor)
        val page = backend.items(slug, locale, cursor, limit)
        EditorialPage(page.items.map { it.toEditorialPlace(urls) }, page.nextCursor?.takeIf(String::isNotBlank))
    }
}

private fun validate(locale: String, limit: Int, slug: String?) {
    val validSlug = slug == null || slug.length in 1..100 && editorialSlug.matches(slug)
    if (locale !in setOf("ru", "be") || limit !in 1..50 || !validSlug)
        throw EditorialCollectionFailure(EditorialCollectionFailureKind.Other, "Invalid editorial request")
}
