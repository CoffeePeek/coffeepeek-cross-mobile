package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.domain.*
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Synthetic values shared by the previews of this package. */
internal val previewNow = Instant.parse("2026-12-27T11:05:09Z")
internal val previewDrinks = listOf(
    LoyaltyDrink("latte", "latte", "Латте", "Latte"),
    LoyaltyDrink("raf", "raf", "Раф с апельсином", "Orange raf"),
)

internal fun previewOffer(
    status: LoyaltyVisitStatus, stamps: Int, kind: LoyaltyBenefitKind = LoyaltyBenefitKind.FreeDrink,
): LoyaltyVisitOffer {
    val permanent = kind == LoyaltyBenefitKind.PermanentDiscount
    return LoyaltyVisitOffer("shop", "Marks", status, LoyaltyProgress(stamps, if (permanent) 0 else 6),
        if (permanent || stamps == 6) LoyaltyVisitResult.Benefit else LoyaltyVisitResult.Stamp, previewBenefit(kind),
        previewDrinks, "latte", "token", previewNow + 3.hours, previewNow)
}

internal fun previewReceipt(
    result: LoyaltyVisitResult, stamps: Int, kind: LoyaltyBenefitKind = LoyaltyBenefitKind.FreeDrink,
) = LoyaltyVisitReceipt("visit-$result-$stamps", "Marks", result, previewDrinks.first(), LoyaltyProgress(stamps, 6),
    stamps == 6, previewBenefit(kind), previewNow, null)

internal fun previewBenefit(kind: LoyaltyBenefitKind) =
    LoyaltyBenefit(kind, 50.takeIf { kind != LoyaltyBenefitKind.FreeDrink })
