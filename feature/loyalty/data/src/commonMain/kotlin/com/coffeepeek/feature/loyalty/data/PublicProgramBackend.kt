package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.loyalty.domain.LoyaltyRepository
import com.coffeepeek.feature.loyalty.domain.ProgramStatus
import com.coffeepeek.feature.loyalty.domain.PublicProgram
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

fun createLoyaltyRepository(plainClient: HttpClient) = LoyaltyRepository { slug ->
    requestResult {
        require(slug.length in 1..100 && slug.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        val response = plainClient.get("/api/loyalty/programs/by-shop/$slug")
        when (response.status) {
            HttpStatusCode.NotFound -> null
            HttpStatusCode.OK -> response.envelopeData<ProgramDto> { IllegalStateException("Program unavailable") }
                .toDomain(slug)
            else -> error("Program request failed: ${response.status.value}")
        }
    }
}

@Serializable
private data class ProgramDto(
    val programId: String,
    val name: String,
    val status: String,
    val rule: RuleDto,
    val points: List<PointDto>,
) {
    fun toDomain(slug: String): PublicProgram {
        val point = points.single { it.slug.equals(slug, ignoreCase = true) }
        return PublicProgram(
            id = programId,
            name = name,
            status = ProgramStatus.valueOf(status),
            threshold = rule.threshold,
            stampPointIds = rule.pointIds.toSet(),
            shopPointId = point.pointId,
            shopId = point.shopId?.takeIf(String::isNotBlank),
        )
    }
}

@Serializable
private data class RuleDto(val threshold: Int, val pointIds: List<String>)

@Serializable
private data class PointDto(val pointId: String, val shopId: String? = null, val slug: String? = null)
