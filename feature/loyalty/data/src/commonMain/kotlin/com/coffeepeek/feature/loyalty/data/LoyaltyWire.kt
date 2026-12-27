package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.feature.loyalty.domain.*
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Instant

@Serializable
internal class DrinkWire(val drinkId: String, val slug: String, val nameRu: String, val nameEn: String) {
    fun toDomain() = LoyaltyDrink(drinkId, slug, nameRu.ifBlank { nameEn }, nameEn.ifBlank { nameRu })
}

@Serializable
internal class VisitPreviewWire(
    val shopId: String, val shopName: String, val status: LoyaltyVisitStatus,
    val stamps: Int, val stampsNeeded: Int, val nextResult: LoyaltyVisitResult,
    val benefitKind: LoyaltyBenefitKind, val discountPercent: Int? = null,
    val drinks: List<DrinkWire>, val suggestedDrinkId: String? = null,
    val visitToken: String? = null, val nextVisitAtUtc: String? = null, val serverTime: String,
) {
    fun toDomain(): LoyaltyVisitOffer {
        check(shopId.isNotBlank())
        check(status != LoyaltyVisitStatus.Ready || !visitToken.isNullOrBlank())
        return LoyaltyVisitOffer(shopId, shopName, status, progress(stamps, stampsNeeded), nextResult,
            benefit(benefitKind, discountPercent), drinks.map { it.toDomain() },
            suggestedDrinkId?.takeIf { id -> drinks.any { it.drinkId == id } },
            visitToken.takeIf { status == LoyaltyVisitStatus.Ready },
            nextVisitAtUtc?.let(Instant::parse), Instant.parse(serverTime))
    }
}

@Serializable
internal class VisitWire(
    val visitId: String, val shopId: String, val shopName: String, val result: LoyaltyVisitResult,
    val drink: DrinkWire, val stamps: Int, val stampsNeeded: Int, val benefitReady: Boolean,
    val benefitKind: LoyaltyBenefitKind, val discountPercent: Int? = null,
    val createdAtUtc: String, val nextVisitAtUtc: String? = null,
) {
    fun toDomain(shop: String): LoyaltyVisitReceipt {
        check(shopId.equals(shop, ignoreCase = true))
        return LoyaltyVisitReceipt(visitId, shopName, result, drink.toDomain(), progress(stamps, stampsNeeded),
            benefitReady, benefit(benefitKind, discountPercent), Instant.parse(createdAtUtc),
            nextVisitAtUtc?.let(Instant::parse))
    }
}

@Serializable
internal class ShownVisitWire(
    val visitId: String, val result: LoyaltyVisitResult, val drink: DrinkWire, val stamps: Int, val stampsNeeded: Int,
    val benefitKind: LoyaltyBenefitKind, val discountPercent: Int? = null, val createdAtUtc: String,
) {
    fun toDomain() = LoyaltyShownVisit(visitId, result, drink.toDomain(), progress(stamps, stampsNeeded),
        benefit(benefitKind, discountPercent), Instant.parse(createdAtUtc))
}

@Serializable
internal class WorkShopWire(val shopId: String, val role: String, val displayName: String? = null) {
    fun toDomain() = LoyaltyWorkShop(shopId, displayName.orEmpty(),
        if (role == "Owner") LoyaltyWorkRole.Owner else LoyaltyWorkRole.Barista)
}

@Serializable
internal class InvitationWire(val invitationId: String, val shopName: String, val expiresAtUtc: String) {
    fun toDomain() = LoyaltyInvitation(invitationId, shopName, Instant.parse(expiresAtUtc))
}

@Serializable
internal class ShopQrWire(
    val shopId: String, val shopName: String, val url: String,
    val refreshAtUtc: String, val expiresAtUtc: String, val serverTime: String,
) {
    fun toDomain(shop: String): LoyaltyShopQr {
        check(shopId.equals(shop, ignoreCase = true) && url.startsWith("https://"))
        val now = Instant.parse(serverTime)
        val refresh = Instant.parse(refreshAtUtc) - now
        val valid = Instant.parse(expiresAtUtc) - now
        check(refresh > Duration.ZERO && refresh <= valid)
        return LoyaltyShopQr(shopName, url, refresh, valid, now)
    }
}

private fun progress(stamps: Int, needed: Int): LoyaltyProgress {
    check(needed >= 0 && stamps >= 0)
    return LoyaltyProgress(stamps, needed)
}

private fun benefit(kind: LoyaltyBenefitKind, percent: Int?): LoyaltyBenefit {
    check(kind == LoyaltyBenefitKind.FreeDrink || percent in 1..100)
    return LoyaltyBenefit(kind, percent.takeIf { kind != LoyaltyBenefitKind.FreeDrink })
}
