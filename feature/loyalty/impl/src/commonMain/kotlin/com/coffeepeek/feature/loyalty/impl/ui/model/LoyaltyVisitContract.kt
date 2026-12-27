package com.coffeepeek.feature.loyalty.impl.ui.model

import com.coffeepeek.feature.loyalty.domain.LoyaltyDrink
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitOffer
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus

/** Stays empty, and nothing about loyalty is shown, while the café is not known to have a program. */
data class LoyaltyVisitState(
    val checking: Boolean = false,
    val offer: LoyaltyVisitOffer? = null,
    val selectedDrinkId: String? = null,
    val confirming: Boolean = false,
    /** The answer was lost after sending: only the same drink can be sent again. */
    val undecided: Boolean = false,
    val receipt: LoyaltyVisitReceipt? = null,
    val problem: LoyaltyProblem? = null,
) {
    val visible: Boolean get() = checking || offer != null || receipt != null || problem != null
    val selectedDrink: LoyaltyDrink? get() = offer?.drinks?.firstOrNull { it.id == selectedDrinkId }
    val canChooseDrink: Boolean get() = !confirming && !undecided
    val canConfirm: Boolean
        get() = !confirming && !checking && offer?.status == LoyaltyVisitStatus.Ready && selectedDrink != null
}

sealed interface LoyaltyVisitAction {
    /** Any text the camera has read. */
    class Scanned(val text: String) : LoyaltyVisitAction
    data class ChooseDrink(val drinkId: String) : LoyaltyVisitAction
    data object Confirm : LoyaltyVisitAction
    data object Retry : LoyaltyVisitAction
}

sealed interface LoyaltyVisitEvent {
    /** The QR belongs to another café, so its own check-in has to open. */
    class OpenLink(val link: String) : LoyaltyVisitEvent
    data class DrinkConfirmed(val slug: String) : LoyaltyVisitEvent
}
