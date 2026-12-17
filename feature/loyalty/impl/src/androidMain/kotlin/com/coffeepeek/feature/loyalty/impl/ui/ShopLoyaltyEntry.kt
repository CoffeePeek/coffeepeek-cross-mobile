package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.feature.loyalty.api.*
import java.util.UUID
import kotlinx.coroutines.delay

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun CheckInLoyaltyEntry(shopId: String, slug: String, available: Boolean, programs: LoyaltyEntry, customer: LoyaltyCheckIns) {
    val resolvedShopId by produceState<String?>(null, shopId, slug, programs) {
        val program = programs.programByShop(slug).getOrNull()
        value = if (program != null && !program.paused && program.stampThreshold != null) {
            program.shopId?.takeIf(String::isNotBlank) ?: shopId.takeIf(String::isNotBlank)
        } else null
    }
    val activeShopId = resolvedShopId ?: return
    val attemptId = rememberSaveable(activeShopId) { UUID.randomUUID().toString() }
    var credited by rememberSaveable(activeShopId) { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val phase by lifecycle.currentStateFlow.collectAsState()
    if (!available || !phase.isAtLeast(Lifecycle.State.STARTED)) return
    TextButton(onClick = { show = true }, enabled = !credited, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (credited) Res.string.loyalty_checkin_success else Res.string.loyalty_checkin_show))
    }
    if (show) CheckInQrSheet(customer, attemptId, activeShopId, credited, { credited = true }) { show = false }
}

@Composable
private fun CheckInQrSheet(
    customer: LoyaltyCheckIns, attemptId: String, shopId: String, credited: Boolean,
    onCredited: () -> Unit, close: () -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    var token by remember(refresh) { mutableStateOf<String?>(null) }
    var status by remember(refresh) { mutableStateOf("loading") }
    val currentOnCredited by rememberUpdatedState(onCredited)
    LaunchedEffect(attemptId, refresh) {
        status = showAndAwaitScan(customer, attemptId, shopId) { token = it }
        token = null
        if (status == "credited") currentOnCredited()
    }
    CoffeePeekSwipeDismissModalBottomSheet(close, stringResource(Res.string.loyalty_close)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            CheckInQrBody(credited, token, status) { refresh++ }
            TextButton(onClick = close) { Text(stringResource(Res.string.loyalty_checkin_close)) }
        }
    }
}

private suspend fun showAndAwaitScan(
    customer: LoyaltyCheckIns, attemptId: String, shopId: String, publishToken: (String) -> Unit,
): String {
    val start = android.os.SystemClock.elapsedRealtime()
    val issued = customer.issueCheckIn(attemptId, shopId).getOrNull() ?: return "error"
    if (issued.status != "pending") return issued.status
    val token = issued.token ?: return "error"
    val end = start + issued.lifetimeMillis
    if (android.os.SystemClock.elapsedRealtime() >= end) return "expired"
    publishToken(token)
    return kotlinx.coroutines.withTimeoutOrNull((end - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(1L)) {
        awaitScan(customer, attemptId, shopId)
    } ?: "expired"
}

private suspend fun awaitScan(customer: LoyaltyCheckIns, attemptId: String, shopId: String): String {
    while (true) {
        delay(2000)
        val response = customer.checkInStatus(attemptId, shopId).getOrNull() ?: continue
        if (response.status != "pending") return response.status
    }
}

@Composable
private fun CheckInQrBody(credited: Boolean, token: String?, status: String, retry: () -> Unit) {
    when {
        credited -> Text(stringResource(Res.string.loyalty_checkin_success))
        token != null -> {
            Text(stringResource(Res.string.loyalty_checkin_show))
            Image(remember(token) { loyaltyQrBitmap(token) }, stringResource(Res.string.loyalty_qr),
                Modifier.size(240.dp).background(Color.White))
        }
        status == "loading" -> Text(stringResource(Res.string.loyalty_qr_loading))
        else -> TextButton(onClick = retry) {
            Text(stringResource(if (status == "expired") Res.string.loyalty_checkin_expired else Res.string.loyalty_checkin_retry))
        }
    }
}
