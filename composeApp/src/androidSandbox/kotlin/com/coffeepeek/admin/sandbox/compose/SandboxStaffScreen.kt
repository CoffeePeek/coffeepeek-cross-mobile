package com.coffeepeek.admin.sandbox.compose

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.R
import com.coffeepeek.admin.sandbox.backend.SandboxStaffOrders
import com.coffeepeek.admin.sandbox.backend.StaffTrial
import com.coffeepeek.admin.sandbox.backend.TrialAction
import com.coffeepeek.admin.sandbox.backend.TrialBenefit
import com.coffeepeek.admin.sandbox.backend.TrialPoint
import com.coffeepeek.admin.sandbox.backend.TrialStep
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekCard
import com.coffeepeek.core.designsystem.component.CoffeePeekRowSeparator
import com.coffeepeek.core.designsystem.component.CoffeePeekStepperRow
import com.coffeepeek.core.designsystem.component.CoffeePeekSwitchRow
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.OrderState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

/** Kept above the dialog so closing and reopening the probe never places a second order. */
@Composable
internal fun SandboxStaffScreen(
    open: Boolean,
    state: StateFlow<StaffTrial>,
    send: (StaffTrial, TrialAction) -> Unit,
    onClose: () -> Unit,
) {
    if (!open) return
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val displayed by state.collectAsStateWithLifecycle()
        var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
        LaunchedEffect(displayed.quote, displayed.step) {
            while (displayed.step == TrialStep.Reserved) {
                now = SystemClock.elapsedRealtime()
                if (displayed.quote?.secondsLeft(now) == 0) break
                delay(500)
            }
        }
        val shown = displayed
        SandboxStaffScreenContent(shown, now, onClose) { action -> send(shown, action) }
    }
}

@Composable
private fun SandboxStaffScreenContent(order: StaffTrial, now: Long, onClose: () -> Unit, send: (TrialAction) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        key(order.step) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(CoffeePeekDimens.spacing4),
                verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4),
            ) {
                CoffeePeekTextButton(onClose) {
                    Text(stringResource(R.string.sandbox_close), color = MaterialTheme.colorScheme.onSurface)
                }
                Text(stringResource(R.string.trial_demo), style = MaterialTheme.typography.labelLarge)
                order.point?.let {
                    Text(stringResource(if (it == TrialPoint.Centre) R.string.trial_centre else R.string.trial_east))
                }
                order.quote?.let { Text(stringResource(R.string.trial_order, it.orderId)) }
                when (order.step) {
                    TrialStep.Point -> {
                        StaffTitle(R.string.trial_points)
                        StaffAction(R.string.trial_centre, TrialAction.Centre, send)
                        StaffAction(R.string.trial_east, TrialAction.East, send)
                    }
                    TrialStep.Guest -> GuestQr(order.point, send)
                    TrialStep.Basket -> Basket(order, send)
                    TrialStep.RetryQuote -> {
                        StaffTitle(R.string.trial_unknown)
                        Text(stringResource(R.string.trial_no_payment))
                        StaffAction(R.string.trial_retry, TrialAction.Retry, send)
                    }
                    TrialStep.Reserved -> Reservation(order, now, send)
                    TrialStep.Unknown -> {
                        StaffTitle(R.string.trial_unknown)
                        Text(stringResource(R.string.trial_hold))
                        StaffAction(R.string.trial_read, TrialAction.ReadOriginal, send)
                    }
                    TrialStep.Receipt -> Receipt(order, send)
                }
            }
        }
    }
}

@Composable
private fun GuestQr(point: TrialPoint?, send: (TrialAction) -> Unit) {
    StaffTitle(R.string.trial_guest)
    Text(stringResource(R.string.trial_balance))
    StaffAction(R.string.trial_earn, TrialAction.AccrualQr, send)
    Text(stringResource(if (point == TrialPoint.East) R.string.trial_redeem_percent else R.string.trial_redeem_free))
    StaffAction(R.string.trial_redeem, TrialAction.RedeemQr, send)
    StaffLink(R.string.trial_change_point, TrialAction.ChangePoint, send)
}

@Composable
private fun Basket(order: StaffTrial, send: (TrialAction) -> Unit) {
    StaffTitle(R.string.trial_basket)
    CoffeePeekCard(contentPadding = PaddingValues(vertical = CoffeePeekDimens.spacing2)) {
        CoffeePeekStepperRow(
            stringResource(R.string.trial_drink), order.count.toString(),
            { send(TrialAction.Remove) }, { send(TrialAction.Add) },
            stringResource(R.string.trial_less), stringResource(R.string.trial_more),
        )
        CoffeePeekRowSeparator()
        if (order.canChooseReward) {
            CoffeePeekSwitchRow(stringResource(R.string.trial_use_new), order.benefit == TrialBenefit.EarnedReward) {
                send(if (it) TrialAction.UseReward else TrialAction.SaveReward)
            }
        } else {
            val label = if (order.benefit == TrialBenefit.None) R.string.trial_add_one else order.benefit.label()
            Text(stringResource(label), Modifier.padding(CoffeePeekDimens.spacing4))
        }
    }
    StaffAction(R.string.trial_quote, TrialAction.Quote, send)
    StaffLink(R.string.trial_change_qr, TrialAction.ChangeQr, send)
}

@Composable
private fun Reservation(order: StaffTrial, now: Long, send: (TrialAction) -> Unit) {
    val quote = checkNotNull(order.quote)
    val left = quote.secondsLeft(now)
    if (left == 0) {
        StaffTitle(R.string.trial_expired)
        StaffAction(R.string.trial_cancel, TrialAction.CancelUnpaid, send)
        StaffLink(R.string.trial_paid_late, TrialAction.ConfirmPaid, send)
        return
    }
    Text(stringResource(R.string.trial_reserved, left / 60, left % 60), style = MaterialTheme.typography.titleLarge)
    Summary(order)
    CoffeePeekSwitchRow(stringResource(R.string.trial_drop), order.dropReply) {
        send(if (it) TrialAction.DropReply else TrialAction.KeepReply)
    }
    val confirm = if (quote.paidDrinks == 0) R.string.trial_free else R.string.trial_confirm
    StaffAction(confirm, TrialAction.ConfirmPaid, send)
    StaffLink(R.string.trial_cancel, TrialAction.CancelUnpaid, send)
}

@Composable
private fun Receipt(order: StaffTrial, send: (TrialAction) -> Unit) {
    when (order.receipt) {
        OrderState.Committed -> {
            StaffTitle(R.string.trial_committed)
            Summary(order)
        }
        OrderState.Cancelled, OrderState.Expired -> StaffTitle(R.string.trial_cancelled)
        else -> {
            StaffTitle(R.string.trial_review)
            return
        }
    }
    StaffAction(R.string.trial_next, TrialAction.NextGuest, send)
}

@Composable
private fun Summary(order: StaffTrial) {
    val quote = checkNotNull(order.quote)
    CoffeePeekCard {
        Text(stringResource(R.string.trial_count, order.count), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(order.benefit.label()))
        if (order.step == TrialStep.Reserved) {
            Text(stringResource(R.string.trial_due, quote.paidDrinks))
            Text(stringResource(R.string.trial_after), Modifier.padding(top = CoffeePeekDimens.spacing4),
                style = MaterialTheme.typography.titleMedium)
        }
        Text(stringResource(R.string.trial_progress, quote.stamps, quote.progress))
        Text(stringResource(R.string.trial_coupons, quote.newCoupons))
    }
}

private fun TrialBenefit.label() = when (this) {
    TrialBenefit.None -> R.string.trial_paid
    TrialBenefit.FreeCoupon -> R.string.trial_redeem_free
    TrialBenefit.DiscountCoupon -> R.string.trial_redeem_percent
    TrialBenefit.EarnedReward -> R.string.trial_earned
}

@Composable
private fun StaffTitle(label: Int) {
    Text(stringResource(label), Modifier.semantics {
        heading()
        liveRegion = LiveRegionMode.Polite
    }, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun StaffAction(label: Int, action: TrialAction, send: (TrialAction) -> Unit) {
    CoffeePeekButton(stringResource(label), { send(action) }, useGlass = false)
}

@Composable
private fun StaffLink(label: Int, action: TrialAction, send: (TrialAction) -> Unit) {
    CoffeePeekTextButton({ send(action) }, Modifier.fillMaxWidth()) {
        Text(stringResource(label), color = MaterialTheme.colorScheme.onSurface)
    }
}

@PreviewLightDark
@Composable
private fun SandboxStaffPreview() = CoffeePeekTheme {
    val basket = StaffTrial(TrialStep.Basket, TrialPoint.Centre, count = 2, benefit = TrialBenefit.EarnedReward)
    val preview = basket.copy(step = TrialStep.Reserved, quote = SandboxStaffOrders.quote(basket, 0))
    SandboxStaffScreenContent(preview, 30_000, {}, {})
}
