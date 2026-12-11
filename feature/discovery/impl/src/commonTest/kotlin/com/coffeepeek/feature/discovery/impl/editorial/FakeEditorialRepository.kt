package com.coffeepeek.feature.discovery.impl.editorial

import com.coffeepeek.feature.discovery.domain.model.*
import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository

internal data class EditorialListRequest(val city: String?, val locale: String, val cursor: String?, val limit: Int)

internal class FakeEditorialRepository : EditorialCollectionsRepository {
    val listRequests = mutableListOf<EditorialListRequest>()
    val detailRequests = mutableListOf<String>()
    val itemRequests = mutableListOf<String>()
    var list: suspend (EditorialListRequest) -> Result<EditorialPage<EditorialCollectionSummary>> = {
        Result.success(EditorialPage(listOf(summary()), null))
    }
    var document: suspend (String) -> Result<EditorialCollectionDetail> = {
        Result.success(EditorialCollectionDetail(summary(), listOf(place("a")), "first-cursor"))
    }
    var page: suspend (String) -> Result<EditorialPage<EditorialCollectionPlace>> = {
        Result.success(EditorialPage(listOf(place("b")), null))
    }

    override suspend fun collections(citySlug: String?, locale: String, cursor: String?, limit: Int): Result<EditorialPage<EditorialCollectionSummary>> {
        val request = EditorialListRequest(citySlug, locale, cursor, limit)
        listRequests += request
        return list(request)
    }
    override suspend fun detail(slug: String, locale: String, limit: Int): Result<EditorialCollectionDetail> {
        detailRequests += slug
        return document(slug)
    }
    override suspend fun items(slug: String, locale: String, cursor: String, limit: Int): Result<EditorialPage<EditorialCollectionPlace>> {
        itemRequests += cursor
        return page(cursor)
    }
}

internal fun summary(revision: String = "r1", slug: String = "filter") = EditorialCollectionSummary(
    "collection", slug, "/collections/$slug", "Filter", revision, visibleShopCount = 2,
)
internal fun place(id: String) = EditorialCollectionPlace(ShopSummary(id, "Shop $id"))
