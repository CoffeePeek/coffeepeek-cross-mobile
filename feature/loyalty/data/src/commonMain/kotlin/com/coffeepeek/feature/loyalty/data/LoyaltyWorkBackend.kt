package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.feature.loyalty.domain.LoyaltyInvitation
import com.coffeepeek.feature.loyalty.domain.LoyaltyShopQr
import com.coffeepeek.feature.loyalty.domain.LoyaltyShownVisit
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRepository
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkShop
import io.ktor.client.HttpClient

fun createLoyaltyWorkRepository(http: HttpClient, currentAccount: () -> Pair<String, Long>?): LoyaltyWorkRepository =
    LoyaltyWorkBackend(LoyaltyRequests(http, currentAccount))

private class LoyaltyWorkBackend(private val requests: LoyaltyRequests) : LoyaltyWorkRepository {
    override suspend fun shops(): Result<List<LoyaltyWorkShop>> = requests.result {
        requests.get("work/access").loyaltyData<List<WorkShopWire>>().map { it.toDomain() }.distinctBy { it.shopId }
    }

    override suspend fun invitations(): Result<List<LoyaltyInvitation>> = requests.result {
        requests.get("work/invitations").loyaltyData<List<InvitationWire>>().map { it.toDomain() }
    }

    override suspend fun answer(invitationId: String, accept: Boolean): Result<List<LoyaltyInvitation>> = requests.result {
        requests.post("work/invitations/$invitationId/${if (accept) "accept" else "decline"}")
            .loyaltyData<List<InvitationWire>>().map { it.toDomain() }
    }

    override suspend fun shopQr(shopId: String): Result<LoyaltyShopQr> = requests.result {
        requests.get("work/shops/$shopId/qr").loyaltyData<ShopQrWire>().toDomain(shopId)
    }

    override suspend fun shownVisits(shopId: String): Result<List<LoyaltyShownVisit>> = requests.result {
        requests.get("work/shops/$shopId/shown-visits").loyaltyData<List<ShownVisitWire>>().map { it.toDomain() }
    }
}
