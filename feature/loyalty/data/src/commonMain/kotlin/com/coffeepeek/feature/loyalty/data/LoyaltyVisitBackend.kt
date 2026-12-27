package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitOffer
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitRepository
import io.ktor.client.HttpClient
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

fun createLoyaltyVisitRepository(http: HttpClient, currentAccount: () -> Pair<String, Long>?): LoyaltyVisitRepository =
    LoyaltyVisitBackend(LoyaltyRequests(http, currentAccount))

private class LoyaltyVisitBackend(private val requests: LoyaltyRequests) : LoyaltyVisitRepository {
    override suspend fun scan(shopSlug: String, code: String?): Result<LoyaltyVisitOffer?> = requests.result {
        val response = requests.post("visits/scan", ScanWire(shopSlug, code))
        if (response.status == HttpStatusCode.NotFound) null
        else response.loyaltyData<VisitPreviewWire>().toDomain()
    }

    override suspend fun confirm(
        requestId: String, shopId: String, drinkId: String, visitToken: String,
    ): Result<LoyaltyVisitReceipt> = requests.result {
        requests.post("visits", ConfirmWire(requestId, shopId, drinkId, visitToken))
            .loyaltyData<VisitWire>().toDomain(shopId)
    }
}

@Serializable private class ScanWire(val shopSlug: String, val code: String?)
@Serializable private class ConfirmWire(val requestId: String, val shopId: String, val drinkId: String, val visitToken: String)
