package com.coffeepeek.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.coffeepeek.BuildConfig
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.*
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import java.util.UUID
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

@Composable
internal fun LoyaltyPilotOverlay(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        if (BuildConfig.DEBUG && BuildConfig.LOYALTY_PILOT && BuildConfig.FLAVOR == "direct" &&
            BuildConfig.APPLICATION_ID == "com.coffeepeek.loyalty.qa") {
            val koin = remember { GlobalContext.get() }
            val reader = remember { koin.get<SessionReader>() }
            val observed by reader.observeSession().collectAsState(reader.peekSession())
            if (reader.isActiveSession(observed)) {
                key(observed?.userId, reader.accountGeneration()) {
                    val access = remember { koin.get<WorkAccessRepository>() }
                    val provider = remember { koin.get<LoyaltyStaffSessionProvider>() }
                    PilotEntry(access, provider, Modifier.align(Alignment.TopEnd).statusBarsPadding())
                }
            }
        }
    }
}

@Composable
internal fun PilotEntry(
    access: WorkAccessRepository, provider: LoyaltyStaffSessionProvider, modifier: Modifier,
    initialDrink: String = "", initialPresentation: String = "",
    issuePresentation: (suspend () -> String?)? = null,
) {
    var grants by remember { mutableStateOf(emptyList<WorkAccess>()) }
    var order by remember { mutableStateOf<LoyaltyStaffSession?>(null) }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(access, provider) {
        grants = access.currentPoints().getOrNull().orEmpty().filter {
            "quote" in it.capabilities && "confirm" in it.capabilities
        }
        if (grants.isNotEmpty()) order = provider.open()
    }
    val session = order ?: return
    Button(onClick = { opened = true }, modifier = modifier.padding(end = 8.dp)) { Text("Loyalty · тест") }
    if (opened) PilotDialog(grants, session, initialDrink, initialPresentation, issuePresentation) { opened = false }
}

private data class PilotBasket(val point: String, val drink: String, val qr: String, val count: String, val coupon: String = "") {
    fun request(): StaffBasket? {
        val quantity = count.toIntOrNull()?.takeIf { it in 1..50 } ?: return null
        val drinkId = runCatching { UUID.fromString(drink.trim()).toString() }.getOrNull() ?: return null
        val token = qr.trim().takeIf { it.length == 64 } ?: return null
        val line = StaffBasketLine(UUID.randomUUID().toString(), drinkId, quantity)
        val benefit = if (coupon.isBlank()) StaffBenefit() else {
            val parsed = runCatching { UUID.fromString(coupon.trim()).toString() }.getOrNull() ?: return null
            StaffBenefit("ExistingCoupon", line.lineId, parsed)
        }
        return StaffBasket(point, token, listOf(line), benefit)
    }
}

private class PilotCheckout(point: String, drink: String, presentation: String) {
    var basket by mutableStateOf(PilotBasket(point, drink, presentation, "1"))
    var result by mutableStateOf<StaffOrderResult?>(null)
    var busy by mutableStateOf(false)
    var askConfirm by mutableStateOf(false)
    val status get() = result?.status
    val hasHold get() = result?.reservation != null || status == StaffOrderStatus.QuoteUncertain
    val canDismiss get() = !busy && !hasHold
    var presentationFailed by mutableStateOf(false)
    val terminal get() = result?.orderState in setOf("Committed", "Cancelled", "Expired")
    suspend fun loadPresentation(issue: suspend () -> String?) {
        if (busy || hasHold) return
        busy = true
        presentationFailed = false
        try {
            val token = issue()
            presentationFailed = token == null
            basket = basket.copy(qr = token.orEmpty())
        } finally { busy = false }
    }
    fun reset() {
        basket = basket.copy(qr = "", count = "1", coupon = "")
        result = null
    }
}

@Composable
private fun PilotDialog(grants: List<WorkAccess>, session: LoyaltyStaffSession, initialDrink: String,
    initialPresentation: String, issuePresentation: (suspend () -> String?)?, close: () -> Unit,) {
    val state = remember { PilotCheckout(grants.first().binding.pointId, initialDrink, initialPresentation) }
    val scope = rememberCoroutineScope()
    val perform: (suspend () -> StaffOrderResult) -> Unit = { operation ->
        if (!state.busy) {
            state.busy = true
            scope.launch {
                try { state.result = operation() } finally { state.busy = false }
            }
        }
    }
    val issue = issuePresentation?.let { request -> { scope.launch { state.loadPresentation(request) }; Unit } }
    AlertDialog(
        onDismissRequest = { if (state.canDismiss) close() },
        title = { Text("Тестовый заказ бариста") },
        text = { PilotFields(grants, state, session, perform, issue) },
        confirmButton = { TextButton(enabled = state.canDismiss, onClick = close) { Text("Закрыть") } },
    )
    if (state.askConfirm) PilotConfirm(state, session, perform)
}

@Composable
private fun PilotFields(
    grants: List<WorkAccess>, state: PilotCheckout, session: LoyaltyStaffSession,
    perform: (suspend () -> StaffOrderResult) -> Unit, issue: (() -> Unit)?,
) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Только тестовая точка и тестовые заказы. Не используйте для реальных оплат.")
        if (!state.hasHold) {
            PilotBasketFields(grants, state)
            if (issue != null) TextButton(enabled = !state.busy, onClick = issue) { Text("Создать QR тестового гостя") }
            if (state.presentationFailed) Text("Не удалось создать тестовый QR.")
        }
        state.result?.let { result ->
            Text(result.orderState ?: result.status.name)
            result.reservation?.let { Text("Отметки: ${it.stampsBefore} → ${it.stampsAfter}") }
        }
        PilotActions(state, session, perform)
    }
}

@Composable
private fun PilotBasketFields(grants: List<WorkAccess>, state: PilotCheckout) {
    val enabled = !state.busy
    val point = state.basket.point
    Text("Точка: $point")
    if (grants.size > 1) TextButton(enabled = enabled, onClick = {
        val index = grants.indexOfFirst { it.binding.pointId == point }
        state.basket = state.basket.copy(point = grants[(index + 1) % grants.size].binding.pointId)
    }) { Text("Следующая точка") }
    OutlinedTextField(state.basket.drink, { state.basket = state.basket.copy(drink = it) },
        enabled = enabled, label = { Text("UUID тестового напитка") }, singleLine = true)
    OutlinedTextField(state.basket.qr, { state.basket = state.basket.copy(qr = it) },
        enabled = enabled, label = { Text("Токен QR гостя") }, singleLine = true,
        visualTransformation = PasswordVisualTransformation())
    OutlinedTextField(state.basket.count, { state.basket = state.basket.copy(count = it) },
        enabled = enabled, label = { Text("Количество") }, singleLine = true)
    OutlinedTextField(state.basket.coupon, { state.basket = state.basket.copy(coupon = it) },
        enabled = enabled, label = { Text("UUID купона (необязательно)") }, singleLine = true)
}

@Composable
private fun PilotActions(
    state: PilotCheckout, session: LoyaltyStaffSession, perform: (suspend () -> StaffOrderResult) -> Unit,
) {
    val enabled = !state.busy
    val result = state.result
    when {
        state.terminal -> TextButton(enabled = enabled, onClick = {
            val orderId = result?.reservation?.orderId ?: return@TextButton
            perform {
                val acknowledged = session.acknowledgeTerminalOrder(orderId)
                if (acknowledged.status == StaffOrderStatus.Observed && acknowledged.orderState == result?.orderState) {
                    state.reset()
                    StaffOrderResult(StaffOrderStatus.RequiresQuote)
                } else acknowledged
            }
        }) { Text("Следующий гость") }
        state.status == StaffOrderStatus.QuoteUncertain ->
            TextButton(enabled = enabled, onClick = { perform { session.retryQuote() } }) { Text("Повторить исходный расчёт") }
        state.hasHold -> PilotHoldActions(state, session, perform)
        else -> TextButton(enabled = enabled && state.basket.request() != null, onClick = {
            val basket = state.basket.request() ?: return@TextButton
            perform { session.quote(basket) }
        }) { Text("Рассчитать заказ") }
    }
}

@Composable
private fun PilotHoldActions(
    state: PilotCheckout, session: LoyaltyStaffSession, perform: (suspend () -> StaffOrderResult) -> Unit,
) {
    val enabled = !state.busy
    if (state.status == StaffOrderStatus.Quoted) {
        TextButton(enabled = enabled, onClick = { state.askConfirm = true }) { Text("Подтвердить тестовую оплату") }
    }
    if (state.status == StaffOrderStatus.Quoted || state.status == StaffOrderStatus.HoldExpired) {
        TextButton(enabled = enabled, onClick = { perform { session.cancelUnpaid() } }) { Text("Отменить неоплаченный заказ") }
    }
    TextButton(enabled = enabled, onClick = { perform { session.reconcile() } }) { Text("Проверить исходный заказ") }
}

@Composable
private fun PilotConfirm(
    state: PilotCheckout, session: LoyaltyStaffSession, perform: (suspend () -> StaffOrderResult) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { state.askConfirm = false },
        title = { Text("Подтвердить тестовую оплату?") },
        text = { Text("Это зафиксирует заказ и применит отметки. Повторно подтверждать заказ после сбоя не нужно.") },
        confirmButton = { TextButton(onClick = {
            state.askConfirm = false
            perform { session.confirmPayment() }
        }) { Text("Подтвердить") } },
        dismissButton = { TextButton(onClick = { state.askConfirm = false }) { Text("Назад") } },
    )
}
