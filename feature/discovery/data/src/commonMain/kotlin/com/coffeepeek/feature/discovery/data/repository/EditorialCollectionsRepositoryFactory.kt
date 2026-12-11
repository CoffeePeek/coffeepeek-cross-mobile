package com.coffeepeek.feature.discovery.data.repository

import com.coffeepeek.feature.discovery.domain.repository.EditorialCollectionsRepository
import io.ktor.client.HttpClient

/** The supplied transport is the application's plain, uncached client with no account credentials. */
fun createEditorialCollectionsRepository(publicClient: HttpClient, apiBaseUrl: String): EditorialCollectionsRepository =
    HttpEditorialCollectionsRepository(publicClient, apiBaseUrl)
