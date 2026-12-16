package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekOutlinedButton
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.feature.loyalty.api.*
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun AndroidLoyaltyRegisterEntry(session: LoyaltyStaffSession, points: List<WorkAccess>, lookup: LoyaltyRegisterLookup, checks: LoyaltyCheckIns) {
    var opened by remember(session) { mutableStateOf(false) }
    CoffeePeekOutlinedButton(onClick = { opened = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.loyalty_staff)) }
    if (opened) RegisterSheet(session, points, lookup, checks) { opened = false }
}

private class RegisterState(val session: LoyaltyStaffSession, val lookup: LoyaltyRegisterLookup, private val points: List<WorkAccess>, private val checks: LoyaltyCheckIns) {
    var point by mutableStateOf(points.first().binding.pointId)
    var scanning by mutableStateOf(false)
    var busy by mutableStateOf(true)
    var checkInCredited by mutableStateOf(false)
    var failedScan by mutableStateOf(false)
    var confirm by mutableStateOf(false)
    var guest by mutableStateOf<LoyaltyGuestAtRegister?>(null)
    var quantities by mutableStateOf<Map<LoyaltyDrink, Int>>(emptyMap())
    private var code: String? = null
    var order by mutableStateOf(StaffOrderResult(StaffOrderStatus.RequiresQuote))
    val terminal get() = order.canAcknowledge
    val unresolved get() = order.reservation != null || order.status in setOf(StaffOrderStatus.QuoteUncertain, StaffOrderStatus.ReconcileRequired)
    val dismissible get() = !busy && !unresolved

    suspend fun scanned(token: String) {
        code = null
        guest = null
        quantities = emptyMap()
        scanning = false
        failedScan = false
        checkInCredited = false
        if (checkInQrToken(token) != null) {
            confirmCheckIn(token)
            return
        }
        lookup.resolve(token, point).fold(onSuccess = {
            code = token
            guest = it
            order = StaffOrderResult(StaffOrderStatus.RequiresQuote)
        }, onFailure = { failedScan = true })
    }

    private suspend fun confirmCheckIn(token: String) {
        val shopId = points.firstOrNull { it.binding.pointId == point }?.shopId
        checkInCredited = shopId != null && checks.scanCheckIn(shopId, token).getOrNull()?.status == "credited"
        failedScan = !checkInCredited
    }

    fun moveTo(pointId: String) {
        point = pointId
        code = null
        guest = null
        quantities = emptyMap()
        failedScan = false
        checkInCredited = false
    }

    fun basket(): StaffBasket? {
        val token = code ?: return null
        val customer = guest ?: return null
        val lines = quantities.map { (drink, count) -> StaffBasketLine(UUID.randomUUID().toString(), drink.id, count) }
        if (lines.isEmpty()) return null
        val benefit = customer.rewardId?.let { id ->
            val line = lines.firstOrNull { it.drinkDefinitionId in customer.rewardDrinkIds } ?: return null
            StaffBenefit("ExistingCoupon", line.lineId, id)
        } ?: StaffBenefit()
        return StaffBasket(point, token, lines, benefit)
    }

    suspend fun nextGuest() {
        val id = order.reservation?.orderId ?: return
        val result = session.acknowledgeTerminalOrder(id)
        if (result.status == StaffOrderStatus.Observed && result.orderState == order.orderState) {
            moveTo(point)
            order = StaffOrderResult(StaffOrderStatus.RequiresQuote)
        } else order = result
    }
}

@Composable
private fun RegisterSheet(
    session: LoyaltyStaffSession, points: List<WorkAccess>, lookup: LoyaltyRegisterLookup, checks: LoyaltyCheckIns, close: () -> Unit,
) {
    val state = remember(session, lookup, checks, points) { RegisterState(session, lookup, points, checks) }
    val scope = rememberCoroutineScope()
    val perform: (suspend () -> Unit) -> Unit = { operation ->
        if (!state.busy) {
            state.busy = true
            scope.launch { try { operation() } finally { state.busy = false } }
        }
    }
    LaunchedEffect(state) {
        try { state.order = session.reconcile() } finally { state.busy = false }
    }
    CoffeePeekSwipeDismissModalBottomSheet(close, stringResource(Res.string.loyalty_close), dismissEnabled = state.dismissible) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.loyalty_order), style = MaterialTheme.typography.titleLarge)
            if (state.unresolved) OrderProgress(state, perform)
            else RegisterBasket(state, points, perform)
        }
    }
    if (state.confirm) AlertDialog(
        onDismissRequest = { state.confirm = false },
        title = { Text(stringResource(Res.string.loyalty_paid)) },
        text = { Text(stringResource(Res.string.loyalty_paid_message)) },
        confirmButton = { TextButton(onClick = {
            state.confirm = false
            perform { state.order = session.confirmPayment() }
        }) { Text(stringResource(Res.string.loyalty_confirm)) } },
        dismissButton = { TextButton(onClick = { state.confirm = false }) { Text(stringResource(Res.string.loyalty_back)) } },
    )
}

@Composable
private fun RegisterBasket(state: RegisterState, points: List<WorkAccess>, perform: (suspend () -> Unit) -> Unit) {
    if (points.size > 1 && !state.scanning) {
        points.forEachIndexed { index, access ->
            val id = access.binding.pointId
            val label = access.displayName ?: stringResource(Res.string.loyalty_point, (index + 1).toString())
            TextButton(onClick = { state.moveTo(id) }, enabled = !state.busy && state.point != id) {
                Text(if (state.point == id) stringResource(Res.string.loyalty_selected, label) else label)
            }
        }
    } else points.firstOrNull { it.binding.pointId == state.point }?.displayName?.let { Text(it) }
    if (state.scanning) {
        Text(stringResource(Res.string.loyalty_scan))
        LoyaltyQrCamera(Modifier.fillMaxWidth().aspectRatio(1f)) { token -> perform { state.scanned(token) } }
        TextButton(onClick = { state.scanning = false }) { Text(stringResource(Res.string.loyalty_close_scanner)) }
        return
    }
    if (state.checkInCredited) Text(stringResource(Res.string.loyalty_checkin_success))
    if (state.failedScan) Text(stringResource(Res.string.loyalty_invalid))
    if (state.order.status == StaffOrderStatus.QuoteRejected) Text(stringResource(Res.string.loyalty_rejected))
    val customer = state.guest
    if (customer == null || state.order.status == StaffOrderStatus.QuoteRejected) {
        CoffeePeekButton(stringResource(Res.string.loyalty_scan_guest), { state.scanning = true }, enabled = !state.busy)
    } else {
        Text(if (customer.rewardId == null) stringResource(Res.string.loyalty_drinks) else stringResource(Res.string.loyalty_reward))
        customer.drinks.forEach { drink -> DrinkQuantity(state, drink) }
        val canQuote = state.quantities.isNotEmpty() &&
            (customer.rewardId == null || state.quantities.keys.any { it.id in customer.rewardDrinkIds })
        CoffeePeekButton(stringResource(Res.string.loyalty_quote), {
            state.basket()?.let { basket -> perform { state.order = state.session.quote(basket) } }
        }, enabled = !state.busy && canQuote)
        TextButton(onClick = { state.scanning = true }, enabled = !state.busy) { Text(stringResource(Res.string.loyalty_rescan)) }
    }
    if (state.busy) Text(stringResource(Res.string.loyalty_checking))
}

@Composable
private fun DrinkQuantity(state: RegisterState, drink: LoyaltyDrink) {
    val count = state.quantities[drink] ?: 0
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(drink.name, Modifier.weight(1f))
        TextButton(enabled = count > 0 && !state.busy, onClick = {
            state.quantities = if (count == 1) state.quantities - drink else state.quantities + (drink to count - 1)
        }) { Text("−") }
        Text(count.toString())
        TextButton(enabled = !state.busy && state.quantities.values.sum() < 50, onClick = {
            state.quantities = state.quantities + (drink to count + 1)
        }) { Text("+") }
    }
}

@Composable
private fun OrderProgress(state: RegisterState, perform: (suspend () -> Unit) -> Unit) {
    val order = state.order
    val enabled = !state.busy
    val session = state.session
    when {
        state.terminal -> {
            Text(when (order.orderState) { "Committed" -> stringResource(Res.string.loyalty_committed); "Cancelled" -> stringResource(Res.string.loyalty_cancelled); else -> stringResource(Res.string.loyalty_expired) })
            CoffeePeekButton(stringResource(Res.string.loyalty_next), { perform { state.nextGuest() } }, enabled = enabled)
        }
        order.status == StaffOrderStatus.QuoteUncertain -> {
            Text(stringResource(Res.string.loyalty_no_response))
            CoffeePeekButton(stringResource(Res.string.loyalty_retry_quote), { perform { state.order = session.retryQuote() } }, enabled = enabled)
        }
        else -> {
            order.reservation?.let {
                Text(stringResource(Res.string.loyalty_stamp_change, it.stampsBefore.toString(), it.stampsAfter.toString()))
                if (it.freeDrinkCount > 0) Text(stringResource(Res.string.loyalty_free_count, it.freeDrinkCount.toString()))
            }
            if (order.canConfirm) {
                CoffeePeekButton(stringResource(Res.string.loyalty_confirm_payment), { state.confirm = true }, enabled = enabled)
            } else Text(stringResource(Res.string.loyalty_reconcile))
            if (order.canCancel)
                TextButton(enabled = enabled, onClick = { perform { state.order = session.cancelUnpaid() } }) { Text(stringResource(Res.string.loyalty_cancel_unpaid)) }
            TextButton(enabled = enabled, onClick = { perform { state.order = session.reconcile() } }) { Text(stringResource(Res.string.loyalty_check_order)) }
        }
    }
}
