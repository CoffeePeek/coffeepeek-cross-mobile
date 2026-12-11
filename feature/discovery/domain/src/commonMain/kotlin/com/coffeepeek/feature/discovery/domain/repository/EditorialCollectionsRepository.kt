package com.coffeepeek.feature.discovery.domain.repository

import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionDetail
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionPlace
import com.coffeepeek.feature.discovery.domain.model.EditorialCollectionSummary
import com.coffeepeek.feature.discovery.domain.model.EditorialPage

/** Public editorial reads never create, mutate or select a personal saved collection. */
interface EditorialCollectionsRepository {
    suspend fun collections(
        citySlug: String?, locale: String, cursor: String? = null, limit: Int = 2,
    ): Result<EditorialPage<EditorialCollectionSummary>>

    suspend fun detail(slug: String, locale: String, limit: Int = 20): Result<EditorialCollectionDetail>

    suspend fun items(
        slug: String, locale: String, cursor: String, limit: Int = 20,
    ): Result<EditorialPage<EditorialCollectionPlace>>
}
