package com.coffeepeek.feature.shop.data.backend

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.shop.domain.model.BranchCoffee
import com.coffeepeek.feature.shop.domain.model.BranchShelf
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import kotlinx.serialization.Serializable

internal class BranchShelfBackend(private val client: HttpClient) {
    suspend fun load(slug: String): Result<BranchShelf> = requestResult {
        require(slug.isCatalogSlug())
        val response = client.get("/api/CoffeeShops") {
            url { appendPathSegments(slug, "coffee-shelf", encodeSlash = true) }
            header(HttpHeaders.CacheControl, "no-store")
        }
        check(response.status == HttpStatusCode.OK)
        val envelope = response.body<BranchShelfResponse>()
        check(envelope.isSuccess)
        requireNotNull(envelope.data).domain()
    }
}

internal fun String.isCatalogSlug() = length in 1..200 && this != "." && this != ".." &&
    all { it.isLetterOrDigit() || it in "-_." }

@Serializable
private data class BranchShelfResponse(val isSuccess: Boolean, val data: ShelfDto? = null)

@Serializable
private data class PackDto(val coffeeSlug: String, val coffeeName: String, val roasterName: String, val weightGrams: Int)

@Serializable
private data class ShelfDto(val shelfVersion: String, val items: List<PackDto>) {
    fun domain(): BranchShelf {
        require(shelfVersion.matches(Regex("[0-9a-fA-F]{64}")) && items.size <= 100)
        val coffees = items.groupBy { it.coffeeSlug }.map { (slug, packs) ->
            val first = packs.first()
            require(slug.isCatalogSlug() && first.coffeeName.isNotBlank() && first.roasterName.isNotBlank())
            require(packs.all { it.weightGrams in 1..100_000 && it.coffeeName == first.coffeeName && it.roasterName == first.roasterName })
            BranchCoffee(slug, first.coffeeName, first.roasterName, packs.map { it.weightGrams }.distinct().sorted())
        }
        return BranchShelf(shelfVersion, coffees)
    }
}
