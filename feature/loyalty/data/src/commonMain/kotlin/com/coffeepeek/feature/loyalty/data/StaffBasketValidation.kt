package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.feature.loyalty.api.StaffBasket
import com.coffeepeek.feature.loyalty.api.StaffBenefit

private val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)
internal fun String.validId() = this != "00000000-0000-0000-0000-000000000000" && uuid.matches(this)

internal fun StaffBasket.valid(): Boolean {
    if (!pointId.validId() || presentationToken.length != 64 || lines.size !in 1..50) return false
    if (lines.any { !it.lineId.validId() || !it.drinkDefinitionId.validId() || it.quantity !in 1..200 }) return false
    val lineIds = lines.map { it.lineId.lowercase() }.toSet()
    return lineIds.size == lines.size && lines.sumOf { it.quantity } <= 200 && selectedBenefit.valid(lineIds)
}

private fun StaffBenefit.valid(lineIds: Set<String>) = when (kind) {
    "None" -> lineId == null && couponId == null
    "ExistingCoupon" -> lineId?.lowercase() in lineIds && couponId?.validId() == true
    "EarnedReward" -> lineId?.lowercase() in lineIds && couponId == null
    else -> false
}
