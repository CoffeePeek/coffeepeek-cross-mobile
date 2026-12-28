package com.coffeepeek.feature.loyalty.impl.ui.model

import com.coffeepeek.feature.loyalty.domain.LoyaltyInvitation
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyShownVisit
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRole
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkShop

data class LoyaltyWorkState(
    val shops: List<LoyaltyWorkShop> = emptyList(),
    val invitations: List<LoyaltyInvitation> = emptyList(),
    val answeringId: String? = null,
    val problem: LoyaltyProblem? = null,
) {
    val worksAsBarista: Boolean get() = shops.any { it.role == LoyaltyWorkRole.Barista }
}

sealed interface LoyaltyWorkAction {
    data object Refresh : LoyaltyWorkAction
    data class Answer(val invitationId: String, val accept: Boolean) : LoyaltyWorkAction
}

data class LoyaltyShopQrState(
    val shops: List<LoyaltyWorkShop> = emptyList(),
    val selectedShopId: String? = null,
    /** Null as soon as the code stops working, so an old one is never shown as valid. */
    val url: String? = null,
    val problem: LoyaltyProblem? = null,
    /** Drinks confirmed since the QR was opened, newest first. */
    val visits: List<LoyaltyShownVisit> = emptyList(),
) {
    val selectedShop: LoyaltyWorkShop? get() = shops.firstOrNull { it.shopId == selectedShopId }
    val loading: Boolean get() = url == null && problem == null
}

sealed interface LoyaltyShopQrAction {
    /** The QR is on screen. Codes and results are requested only until [Hidden]. */
    data object Shown : LoyaltyShopQrAction
    data object Hidden : LoyaltyShopQrAction
    data class Choose(val shopId: String) : LoyaltyShopQrAction
}

/** Remembers which café this person showed last. */
interface LoyaltyShopChoice {
    suspend fun load(): String?
    suspend fun save(shopId: String)
}
