package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.feature.loyalty.domain.CouponStatus
import com.coffeepeek.feature.loyalty.domain.PointBinding
import com.coffeepeek.feature.loyalty.domain.WalletCoupon
import com.coffeepeek.feature.loyalty.domain.WalletPage
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Coupon projection only. Cards and marketing fields are intentionally not used to authorize actions. */
@Serializable
internal data class WalletDto(
    val coupons: List<WalletCouponDto>,
    val serverTime: String,
    val nextCursor: String? = null,
) {
    fun toDomain() = WalletPage(coupons.map { it.toDomain() }, Instant.parse(serverTime).toEpochMilliseconds(), nextCursor)
}

@Serializable
internal data class WalletCouponDto(
    val couponId: String,
    val membershipId: String,
    val status: String,
    val canPresent: Boolean,
    val expiresAtUtc: String,
) {
    fun toDomain() = WalletCoupon(
        couponId, membershipId, CouponStatus.valueOf(status), canPresent, Instant.parse(expiresAtUtc).toEpochMilliseconds(),
    )
}

@Serializable
internal data class WorkPointDto(
    val businessId: String,
    val pointId: String,
    val shopId: String? = null,
    val role: String,
    val grantId: String? = null,
    val accessRevision: Long,
    val capabilities: List<String>,
    val displayName: String? = null,
) {
    fun toDomain(): WorkAccess {
        require((role == "Owner" && grantId == null) || (role == "Staff" && grantId != null))
        val binding = PointBinding(businessId, pointId, grantId, accessRevision)
        return WorkAccess(binding, capabilities.toSet(), displayName?.takeIf(String::isNotBlank), shopId)
    }
}
