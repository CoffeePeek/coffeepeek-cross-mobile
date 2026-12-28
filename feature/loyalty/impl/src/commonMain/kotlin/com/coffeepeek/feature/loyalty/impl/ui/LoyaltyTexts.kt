package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.domain.LoyaltyBenefit
import com.coffeepeek.feature.loyalty.domain.LoyaltyBenefitKind
import com.coffeepeek.feature.loyalty.domain.LoyaltyDrink
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyProgress
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitOffer
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitResult
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus
import com.coffeepeek.feature.loyalty.impl.resources.*
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrState
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitState
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Instant

/** Which text to show and what goes into it. Compose reads the resource, iOS looks up the same key in its own table. */
class LoyaltyText(val resource: StringResource, vararg args: Any) {
    val args: List<String> = args.map { it.toString() }
}

fun LoyaltyDrink.label(languageTag: String?): String = if (languageTag?.startsWith("en") == true) nameEn else nameRu

fun LoyaltyVisitOffer.title(): LoyaltyText =
    if (nextResult == LoyaltyVisitResult.Benefit) benefit.nextText()
    else LoyaltyText(Res.string.loyalty_progress, progress.stamps, progress.roundSize)

/** Null while the drink can be confirmed: then there is a button instead of an explanation. */
fun LoyaltyVisitOffer.explanation(now: Instant): LoyaltyText? = when (status) {
    LoyaltyVisitStatus.Ready -> null
    LoyaltyVisitStatus.CodeExpired -> LoyaltyText(Res.string.loyalty_code_expired)
    LoyaltyVisitStatus.PrintedQrOff -> LoyaltyText(Res.string.loyalty_printed_off)
    LoyaltyVisitStatus.LimitActive -> LoyaltyText(Res.string.loyalty_limit, nextVisitAt?.let { loyaltyMoment(it, now) }.orEmpty())
    LoyaltyVisitStatus.Paused -> LoyaltyText(Res.string.loyalty_paused)
    LoyaltyVisitStatus.ScanRequired -> LoyaltyText(
        if (nextResult == LoyaltyVisitResult.Benefit) Res.string.loyalty_scan_for_benefit else Res.string.loyalty_scan_for_stamp)
}

/** The button that confirms the drink. */
fun LoyaltyVisitOffer.claim(): LoyaltyText = when {
    nextResult == LoyaltyVisitResult.Stamp -> LoyaltyText(Res.string.loyalty_get_stamp)
    benefit.kind == LoyaltyBenefitKind.FreeDrink -> LoyaltyText(Res.string.loyalty_get_free)
    else -> LoyaltyText(Res.string.loyalty_get_discount, benefit.discountPercent ?: 0)
}

/** The scan button, when a scan can help. */
fun LoyaltyVisitState.scanText(): LoyaltyText? = when {
    offer?.status == LoyaltyVisitStatus.ScanRequired -> LoyaltyText(Res.string.loyalty_scan)
    offer?.status == LoyaltyVisitStatus.CodeExpired || offer?.status == LoyaltyVisitStatus.PrintedQrOff ||
        problem == LoyaltyProblem.WrongQr && !undecided && (offer == null || offer.status == LoyaltyVisitStatus.Ready) ->
        LoyaltyText(Res.string.loyalty_scan_again)
    else -> null
}

val LoyaltyVisitState.canRetry: Boolean
    get() = undecided || offer?.status != LoyaltyVisitStatus.Ready && problem in REPEATABLE

fun LoyaltyVisitState.problemText(): LoyaltyText? =
    if (undecided && problem != null) LoyaltyText(Res.string.loyalty_undecided) else problem?.text()

/** The line the guest shows to the barista. */
fun LoyaltyVisitReceipt.title(): LoyaltyText = when {
    result == LoyaltyVisitResult.Stamp -> progress.stampText()
    benefit.kind == LoyaltyBenefitKind.FreeDrink -> LoyaltyText(Res.string.loyalty_received_free)
    else -> LoyaltyText(Res.string.loyalty_received_discount, benefit.discountPercent ?: 0)
}

fun LoyaltyVisitReceipt.hint(): LoyaltyText =
    LoyaltyText(if (result == LoyaltyVisitResult.Stamp) Res.string.loyalty_receipt_hint else Res.string.loyalty_benefit_hint)

/** The line the barista sees after the scan. */
fun baristaResult(result: LoyaltyVisitResult, progress: LoyaltyProgress, benefit: LoyaltyBenefit): LoyaltyText = when {
    result == LoyaltyVisitResult.Stamp -> progress.stampText()
    benefit.kind == LoyaltyBenefitKind.FreeDrink -> LoyaltyText(Res.string.loyalty_result_free)
    else -> LoyaltyText(Res.string.loyalty_result_discount, benefit.discountPercent ?: 0)
}

fun LoyaltyShopQrState.statusText(): LoyaltyText = LoyaltyText(when {
    problem == LoyaltyProblem.NoAccess -> Res.string.loyalty_qr_no_access
    problem != null -> if (url == null) Res.string.loyalty_qr_offline else Res.string.loyalty_qr_stale
    url == null -> Res.string.loyalty_qr_loading
    else -> Res.string.loyalty_qr_hint
})

fun LoyaltyBenefit.nextText(): LoyaltyText = when (kind) {
    LoyaltyBenefitKind.FreeDrink -> LoyaltyText(Res.string.loyalty_next_free)
    LoyaltyBenefitKind.DrinkDiscount -> LoyaltyText(Res.string.loyalty_next_discount, discountPercent ?: 0)
    LoyaltyBenefitKind.PermanentDiscount -> LoyaltyText(Res.string.loyalty_permanent_discount, discountPercent ?: 0)
}

fun LoyaltyProblem.text(): LoyaltyText = LoyaltyText(when (this) {
    LoyaltyProblem.CodeExpired -> Res.string.loyalty_code_expired
    LoyaltyProblem.WrongQr -> Res.string.loyalty_wrong_qr
    LoyaltyProblem.PrintedQrOff -> Res.string.loyalty_printed_off
    LoyaltyProblem.Paused -> Res.string.loyalty_paused
    LoyaltyProblem.DrinkNotEligible -> Res.string.loyalty_drink_not_eligible
    LoyaltyProblem.InvitationUnavailable -> Res.string.loyalty_invitation_unavailable
    LoyaltyProblem.TooManyRequests -> Res.string.loyalty_too_many
    LoyaltyProblem.NoConnection -> Res.string.loyalty_no_connection
    LoyaltyProblem.LimitActive, LoyaltyProblem.NoAccess, LoyaltyProblem.Unavailable -> Res.string.loyalty_unavailable
})

private fun LoyaltyProgress.stampText() = LoyaltyText(Res.string.loyalty_received_stamp, stamps, roundSize)

private val REPEATABLE = setOf(LoyaltyProblem.NoConnection, LoyaltyProblem.Unavailable, LoyaltyProblem.TooManyRequests)
