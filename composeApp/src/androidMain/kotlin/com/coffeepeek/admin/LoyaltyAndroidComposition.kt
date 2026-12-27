package com.coffeepeek.admin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coffeepeek.admin.di.attribution.AppAttribution
import com.coffeepeek.admin.di.loyalty.LocalLoyaltyAppSlots
import com.coffeepeek.admin.di.loyalty.LoyaltyAccount
import com.coffeepeek.admin.di.loyalty.LoyaltyAppSlots
import com.coffeepeek.admin.di.loyalty.LoyaltyViewModels
import com.coffeepeek.admin.di.loyalty.loyaltyAccount
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyOwnerQrEntry
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyScanner
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyScannerScreen
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyShopQrScreen
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyVisitEntry
import com.coffeepeek.feature.loyalty.impl.ui.LoyaltyWorkEntry
import com.coffeepeek.feature.shop.api.CheckInLoyaltySlot
import com.coffeepeek.feature.shop.api.LocalCheckInLoyalty
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/** Supplies loyalty to the check-in, Settings and the business tab. Sandbox passes its own [scanner]: it has no camera. */
@Composable
internal fun ProvideAndroidLoyalty(
    scanner: LoyaltyScanner = { onRead, onClose -> LoyaltyScannerScreen(onRead, onClose) }, content: @Composable () -> Unit,
) {
    val sessions = koinInject<SessionReader>()
    val models = koinInject<LoyaltyViewModels>()
    val accounts = remember(sessions) { sessions.observeSession().map { sessions.loyaltyAccount() } }
    val account by accounts.collectAsState(sessions.loyaltyAccount())
    val slots = remember(account) { account?.let { workSlots(it, models) } ?: LoyaltyAppSlots() }
    val checkIn = remember<CheckInLoyaltySlot>(account, scanner) { account?.let { checkInSlot(it, models, scanner) } ?: { _, _ -> } }
    CompositionLocalProvider(LocalLoyaltyAppSlots provides slots, LocalCheckInLoyalty provides checkIn, content = content)
}

private fun checkInSlot(account: LoyaltyAccount, models: LoyaltyViewModels, scanner: LoyaltyScanner): CheckInLoyaltySlot =
    { slug, onDrink ->
        if (slug.isNotBlank()) LoyaltyVisitEntry(viewModel(key = "loyalty-visit:$account:$slug") { models.visit(slug) },
            scanner, openLink = { AppAttribution.open(it) }, onDrink = onDrink)
    }

private fun workSlots(account: LoyaltyAccount, models: LoyaltyViewModels): LoyaltyAppSlots {
    val qr: @Composable (() -> Unit) -> Unit = { onClose ->
        LoyaltyShopQrScreen(viewModel(key = "loyalty-qr:$account") { models.shopQr(account) }, onClose)
    }
    return LoyaltyAppSlots(
        work = { LoyaltyWorkEntry(viewModel(key = "loyalty-work:$account") { models.work() }, qr) },
        ownerQr = { LoyaltyOwnerQrEntry(viewModel(key = "loyalty-work:$account") { models.work() }, qr) },
    )
}
