package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.loyalty.api.StaffBasket
import com.coffeepeek.feature.loyalty.api.StaffBasketLine
import com.coffeepeek.feature.loyalty.api.StaffBenefit
import com.coffeepeek.feature.loyalty.domain.OrderState
import com.coffeepeek.feature.loyalty.domain.PointBinding
import com.coffeepeek.feature.loyalty.domain.WorkAccess

/** Local staff principal. A fixture QR is a choice, never camera input or a stored presentation token. */
internal enum class TrialPoint { Centre, East }
internal enum class TrialBenefit { None, FreeCoupon, DiscountCoupon, EarnedReward }
internal enum class TrialStep { Point, Guest, Basket, RetryQuote, Reserved, Unknown, Receipt }

internal enum class TrialAction {
    Centre, East, ChangePoint, AccrualQr, RedeemQr, ChangeQr,
    Add, Remove, Retry, UseReward, SaveReward, Quote, DropReply, KeepReply,
    ConfirmPaid, CancelUnpaid, ReadOriginal, NextGuest,
}

/** This test guest starts at 4/5. Each trial is independent, not a balance stored in the application. */
internal data class TrialQuote(
    val orderId: Int,
    val expiresAt: Long,
    val stamps: Int,
    val progress: Int,
    val newCoupons: Int,
    val paidDrinks: Int,
) {
    fun secondsLeft(now: Long): Int = ((expiresAt - now + 999) / 1000).coerceIn(0, 300).toInt()
}

/** Self-contained fixture service. The UI displays only its receipt, not its unobserved decision. */
internal object SandboxStaffOrders {
    private val grants = TrialPoint.entries.map { WorkAccess(binding(it), setOf("quote", "confirm")) }

    private fun binding(point: TrialPoint) = PointBinding("demo", point.name, "demo-staff", 1)

    fun allowed(point: TrialPoint) = grants.any {
        it.permits(binding(point), "quote") && it.permits(binding(point), "confirm")
    }

    fun quote(order: StaffTrial, now: Long): TrialQuote {
        check(order.step == TrialStep.Basket && order.point?.let(::allowed) == true)
        check(order.count in 1..5)
        val stamps = order.count - if (order.benefit == TrialBenefit.None) 0 else 1
        val paid = if (order.benefit == TrialBenefit.DiscountCoupon) order.count else stamps
        val usedNow = if (order.benefit == TrialBenefit.EarnedReward) 1 else 0
        val total = 4 + stamps
        check(total / 5 >= usedNow)
        return TrialQuote(order.number, now + 300_000L, stamps, total % 5, total / 5 - usedNow, paid)
    }
}

/** Fixture-only basket and screen state. Never contains the QR or a real account identifier. */
internal data class StaffTrial(
    val step: TrialStep = TrialStep.Point,
    val point: TrialPoint? = null,
    val number: Int = 1,
    val count: Int = 1,
    val benefit: TrialBenefit = TrialBenefit.None,
    val quote: TrialQuote? = null,
    val dropReply: Boolean = false,
    val receipt: OrderState? = null,
) {
    val canChooseReward: Boolean
        get() = count >= 2 && (benefit == TrialBenefit.None || benefit == TrialBenefit.EarnedReward)

    fun edit(action: TrialAction): StaffTrial = when (step) {
        TrialStep.Point -> choosePoint(action)
        TrialStep.Guest -> scan(action)
        TrialStep.Basket -> changeBasket(action)
        TrialStep.Reserved -> when (action) {
            TrialAction.DropReply -> copy(dropReply = true)
            TrialAction.KeepReply -> copy(dropReply = false)
            else -> this
        }
        else -> this
    }

    private fun choosePoint(action: TrialAction): StaffTrial {
        val selected = when (action) {
            TrialAction.Centre -> TrialPoint.Centre
            TrialAction.East -> TrialPoint.East
            else -> return this
        }
        if (!SandboxStaffOrders.allowed(selected)) return this
        return copy(step = TrialStep.Guest, point = selected)
    }

    private fun scan(action: TrialAction): StaffTrial = when (action) {
        TrialAction.ChangePoint -> StaffTrial(number = number)
        TrialAction.AccrualQr -> copy(step = TrialStep.Basket)
        TrialAction.RedeemQr -> copy(
            step = TrialStep.Basket,
            benefit = if (point == TrialPoint.East) TrialBenefit.DiscountCoupon else TrialBenefit.FreeCoupon,
        )
        else -> this
    }

    private fun changeBasket(action: TrialAction): StaffTrial = when (action) {
        TrialAction.Add -> copy(count = (count + 1).coerceAtMost(5))
        TrialAction.Remove -> copy(
            count = (count - 1).coerceAtLeast(1),
            benefit = if (count == 2 && benefit == TrialBenefit.EarnedReward) TrialBenefit.None else benefit,
        )
        TrialAction.UseReward -> if (canChooseReward) copy(benefit = TrialBenefit.EarnedReward) else this
        TrialAction.SaveReward -> if (canChooseReward) copy(benefit = TrialBenefit.None) else this
        TrialAction.ChangeQr -> StaffTrial(TrialStep.Guest, point, number)
        else -> this
    }

    fun intent(): StaffBasket {
        val line = trialId(3)
        val chosen = when (benefit) {
            TrialBenefit.None -> StaffBenefit()
            TrialBenefit.EarnedReward -> StaffBenefit("EarnedReward", line)
            TrialBenefit.FreeCoupon, TrialBenefit.DiscountCoupon -> StaffBenefit("ExistingCoupon", line, trialId(4))
        }
        val mode = if (chosen.couponId == null) 'a' else 'b'
        val presentation = number.toString().padStart(64, mode)
        return StaffBasket(
            trialId(checkNotNull(point).ordinal + 1), presentation,
            listOf(StaffBasketLine(line, trialId(5), count)), chosen,
        )
    }
}

internal fun trialId(index: Int) = "c0ffee00-1000-4000-8000-${index.toString().padStart(12, '0')}"
