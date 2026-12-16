package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekOutlinedButton
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.feature.loyalty.api.*
import java.util.UUID
import kotlinx.coroutines.delay

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun CheckInLoyaltyEntry(shopId: String, slug: String, available: Boolean, programs: LoyaltyEntry, customer: LoyaltyCheckIns) {
    val eligible by produceState(false, slug, programs) {
        val program = programs.programByShop(slug).getOrNull()
        value = program != null && !program.paused && program.stampThreshold != null
    }
    if (!eligible) return
    val attemptId = rememberSaveable(shopId) { UUID.randomUUID().toString() }
    var credited by rememberSaveable(shopId) { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val phase by lifecycle.currentStateFlow.collectAsState()
    if (!available || !phase.isAtLeast(Lifecycle.State.STARTED)) return
    TextButton(onClick = { show = true }, enabled = !credited, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (credited) Res.string.loyalty_checkin_success else Res.string.loyalty_checkin_show))
    }
    if (!show) return
    CoffeePeekSwipeDismissModalBottomSheet({ show = false }, stringResource(Res.string.loyalty_close)) {
        var refresh by remember { mutableIntStateOf(0) }
        var token by remember(refresh) { mutableStateOf<String?>(null) }
        var status by remember(refresh) { mutableStateOf("loading") }
        LaunchedEffect(attemptId, refresh) {
            val start = android.os.SystemClock.elapsedRealtime()
            val issued = customer.issueCheckIn(attemptId, shopId).getOrNull()
            if (issued?.status == "credited") { credited = true; return@LaunchedEffect }
            if (issued == null || issued.status != "pending" || issued.token == null) {
                status = issued?.status ?: "error"
                return@LaunchedEffect
            }
            token = issued.token
            val end = start + issued.lifetimeMillis
            while (android.os.SystemClock.elapsedRealtime() < end) {
                delay(2000)
                val response = customer.checkInStatus(attemptId, shopId).getOrNull() ?: continue
                if (response.status == "credited") { credited = true; return@LaunchedEffect }
                if (response.status != "pending") { status = response.status; token = null; return@LaunchedEffect }
            }
            token = null
            status = "expired"
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            val visible = token
            when {
                credited -> Text(stringResource(Res.string.loyalty_checkin_success))
                visible != null -> {
                    Text(stringResource(Res.string.loyalty_checkin_show))
                    Image(remember(visible) { loyaltyQrBitmap(visible) }, stringResource(Res.string.loyalty_qr),
                        Modifier.size(240.dp).background(Color.White))
                }
                status == "loading" -> Text(stringResource(Res.string.loyalty_qr_loading))
                else -> TextButton(onClick = { refresh++ }) {
                    Text(stringResource(if (status == "expired") Res.string.loyalty_checkin_expired else Res.string.loyalty_checkin_retry))
                }
            }
            TextButton(onClick = { show = false }) { Text(stringResource(Res.string.loyalty_checkin_close)) }
        }
    }
}
