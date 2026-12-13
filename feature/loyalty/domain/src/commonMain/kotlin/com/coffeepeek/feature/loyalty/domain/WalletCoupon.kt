package com.coffeepeek.feature.loyalty.domain

/** Reserved is a wallet projection, not a persisted coupon status. */
enum class CouponStatus { Available, Reserved, Used, Expired, Voided }

/** A claim receipt is not a wallet snapshot and cannot authorize presentation. */
data class WalletCoupon(
    val couponId: String,
    val membershipId: String,
    val status: CouponStatus,
    val canPresent: Boolean,
    val expiresAtEpochMillis: Long,
) {
    init {
        require(couponId.isNotBlank() && membershipId.isNotBlank())
    }

    fun statusAt(serverTimeMillis: Long): CouponStatus = when (status) {
        CouponStatus.Available, CouponStatus.Reserved ->
            if (serverTimeMillis >= expiresAtEpochMillis) CouponStatus.Expired else status
        else -> status
    }

    fun mayPresent(serverTimeMillis: Long): Boolean =
        canPresent && statusAt(serverTimeMillis) == CouponStatus.Available
}

data class WalletPage(
    val coupons: List<WalletCoupon>,
    val serverTimeMillis: Long,
    val nextCursor: String?,
)

fun interface WalletRepository {
    suspend fun page(cursor: String?): Result<WalletPage>
}
