package com.coffeepeek.feature.shop.data.backend

import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.shop.data.mapper.toFlexibleInt
import com.coffeepeek.feature.shop.domain.model.SimilarShop
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

internal class SimilarShopsBackend(private val client: HttpClient) {
    suspend fun load(slug: String): Result<List<SimilarShop>> = requestResult {
        require(slug.isCatalogSlug())
        val response = client.get("/api/v1/coffee-shops") { url { appendPathSegments(slug, "similar", encodeSlash = true) } }
        check(response.status == HttpStatusCode.OK)
        val envelope = response.body<SimilarShopsResponse>()
        check(envelope.isSuccess)
        requireNotNull(envelope.data).items.map { it.toDomain() }
            .filter { it.slug.isCatalogSlug() && it.slug != slug && it.title.isNotBlank() }.distinctBy { it.slug }
    }
}

@Serializable
private data class SimilarShopsResponse(val isSuccess: Boolean, val data: SimilarShopsDto? = null)

@Serializable
private data class SimilarShopsDto(val items: List<SimilarShopDto> = emptyList())

@Serializable
private data class SimilarShopDto(
    val address: ShopAddressDto, val name: String = "", val addressLine: String? = null,
    val coverPhoto: ShopPhotoDto? = null, val rating: Double? = null, val checkInCount: JsonElement? = null,
) {
    fun toDomain() = SimilarShop(
        slug = address.slug, title = name.trim(), address = addressLine?.trim()?.takeIf(String::isNotEmpty),
        photoUrl = coverPhoto?.let { it.urls?.card?.takeIf(String::isNotBlank) ?: it.fullUrl?.takeIf(String::isNotBlank) },
        rating = rating?.takeIf { it > 0 }, reviewCount = checkInCount.toFlexibleInt(),
    )
}
