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

@Composable
fun AndroidLoyaltyWalletEntry(wallet: LoyaltyGuestWallet) {
    var opened by remember(wallet) { mutableStateOf(false) }
    CoffeePeekOutlinedButton(onClick = { opened = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.loyalty_wallet)) }
    if (opened) CoffeePeekSwipeDismissModalBottomSheet({ opened = false }, stringResource(Res.string.loyalty_close)) {
        WalletContent(wallet)
    }
}

private data class PresentationSelection(val membershipId: String, val rewardId: String?)
private class WalletState {
    var page by mutableStateOf<LoyaltyWalletSnapshot?>(null)
    var selected by mutableStateOf<PresentationSelection?>(null)
    var code by mutableStateOf<LoyaltyQr?>(null)
    var failed by mutableStateOf(false)
    var expired by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
    var cursor by mutableStateOf<String?>(null)
    fun reload() {
        selected = null
        code = null
        cursor = null
        page = null
        revision++
    }
}

@Composable
private fun WalletContent(wallet: LoyaltyGuestWallet) {
    val state = remember(wallet) { WalletState() }
    LaunchedEffect(wallet, state.revision, state.cursor) {
        state.failed = false
        wallet.wallet(state.cursor).fold(onSuccess = { segment ->
            val previous = state.page.takeIf { state.cursor != null }
            state.page = segment.copy(cards = (previous?.cards.orEmpty() + segment.cards).distinctBy { it.membershipId },
                rewards = (previous?.rewards.orEmpty() + segment.rewards).distinctBy { it.id })
        }, onFailure = { state.failed = true })
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.loyalty_wallet), style = MaterialTheme.typography.titleLarge)
        val selected = state.selected
        val page = state.page
        when {
            selected != null -> WalletQr(wallet, state, selected)
            state.failed -> { Text(stringResource(Res.string.loyalty_wallet_error)); TextButton(onClick = state::reload) { Text(stringResource(Res.string.loyalty_retry)) } }
            page == null -> Text(stringResource(Res.string.loyalty_wallet_loading))
            else -> WalletCards(state, page)
        }
    }
}

@Composable
private fun WalletCards(state: WalletState, page: LoyaltyWalletSnapshot) {
    if (page.cards.isEmpty()) Text(stringResource(Res.string.loyalty_empty))
    page.cards.forEach { card ->
        Text(card.name, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.loyalty_progress, card.progress.toString(), card.threshold.toString()))
        if (card.canAccrue) CoffeePeekButton(stringResource(Res.string.loyalty_show_qr), { state.selected = PresentationSelection(card.membershipId, null) })
        page.rewards.filter { it.membershipId == card.membershipId }.forEach { reward ->
            CoffeePeekOutlinedButton(onClick = { state.selected = PresentationSelection(card.membershipId, reward.id) }) {
                Text(stringResource(Res.string.loyalty_reward_qr))
            }
        }
    }
    page.nextCursor?.let { cursor ->
        TextButton(onClick = { state.cursor = cursor }) { Text(stringResource(Res.string.loyalty_more)) }
    }
    TextButton(onClick = state::reload) { Text(stringResource(Res.string.loyalty_refresh)) }
}

@Composable
private fun WalletQr(wallet: LoyaltyGuestWallet, state: WalletState, selected: PresentationSelection) {
    var attempt by remember(selected) { mutableIntStateOf(0) }
    val requestId = remember(selected) { UUID.randomUUID().toString() }
    LaunchedEffect(wallet, selected, attempt) {
        state.code = null
        state.failed = false
        state.expired = false
        val started = android.os.SystemClock.elapsedRealtime()
        val qr = wallet.issue(requestId, selected.membershipId, selected.rewardId).getOrElse {
            state.failed = true
            return@LaunchedEffect
        }
        val remaining = qr.lifetimeMillis - (android.os.SystemClock.elapsedRealtime() - started)
        if (remaining > 0) {
            state.code = qr
            delay(remaining)
        }
        state.code = null
        state.expired = true
    }
    Text(if (selected.rewardId == null) stringResource(Res.string.loyalty_earn) else stringResource(Res.string.loyalty_claim))
    val qr = state.code
    when {
        qr != null -> {
            val bitmap = remember(qr) { loyaltyQrBitmap(qr.token) }
            QrFrame { Image(bitmap, stringResource(Res.string.loyalty_qr), Modifier.size(240.dp).background(Color.White)) }
        }
        state.expired -> Text(stringResource(Res.string.loyalty_qr_expired))
        state.failed -> { Text(stringResource(Res.string.loyalty_qr_error)); TextButton(onClick = { attempt++ }) { Text(stringResource(Res.string.loyalty_retry)) } }
        else -> Text(stringResource(Res.string.loyalty_qr_loading))
    }
    TextButton(onClick = state::reload) { Text(stringResource(Res.string.loyalty_to_cards)) }
}

@Composable
private fun QrFrame(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
}
