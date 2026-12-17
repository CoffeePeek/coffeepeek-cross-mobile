package com.coffeepeek.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.BuildConfig
import com.coffeepeek.admin.di.loyalty.LocalLoyaltyAppSlots
import com.coffeepeek.admin.di.loyalty.LoyaltyAppSlots
import com.coffeepeek.admin.di.loyalty.loyaltyAccount
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.api.LoyaltyRegisterLookup
import com.coffeepeek.feature.loyalty.api.LoyaltyStaffSession
import com.coffeepeek.feature.loyalty.api.LoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.data.LoyaltyCustomerTransport
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import com.coffeepeek.feature.loyalty.impl.ui.AndroidLoyaltyRegisterEntry
import com.coffeepeek.feature.loyalty.impl.ui.AndroidLoyaltyWalletSheet
import com.coffeepeek.feature.loyalty.impl.ui.CheckInLoyaltyEntry
import com.coffeepeek.feature.shop.api.LocalCheckInLoyalty
import kotlinx.coroutines.flow.map
import org.koin.core.context.GlobalContext

@Composable
internal fun ProvideAndroidLoyalty(content: @Composable () -> Unit) {
    if (BuildConfig.BUILD_TYPE == "sandbox") {
        content()
        return
    }
    val graph = remember { GlobalContext.get() }
    val sessions = remember { graph.get<SessionReader>() }
    val identities = remember(sessions) { sessions.observeSession().map { sessions.loyaltyAccount() } }
    val owner by identities.collectAsState(sessions.loyaltyAccount())
    val programs = remember { graph.get<LoyaltyEntry>() }
    val customer = remember(owner) {
        owner?.let { LoyaltyCustomerTransport(graph.get<ApiClients>().client, sessions::loyaltyAccount) }
    }
    val slots = remember(customer) {
        if (customer == null) LoyaltyAppSlots()
        else signedInSlots(customer, graph.get(), graph.get())
    }
    val checkIn: @Composable (String, String, Boolean) -> Unit = { shopId, slug, available ->
        if (customer != null && slug.isNotBlank()) key(customer, shopId, slug) {
            CheckInLoyaltyEntry(shopId, slug, available, programs, customer)
        }
    }
    CompositionLocalProvider(
        LocalLoyaltyAppSlots provides slots, LocalCheckInLoyalty provides checkIn, content = content,
    )
}

private fun signedInSlots(
    customer: LoyaltyCustomerTransport,
    access: WorkAccessRepository,
    staff: LoyaltyStaffSessionProvider,
): LoyaltyAppSlots {
    val lookup = customer.registerLookup()
    return LoyaltyAppSlots(
        walletAvailable = true,
        walletSheet = { opened, onDismiss -> AndroidLoyaltyWalletSheet(customer, opened, onDismiss) },
        register = { key(customer) { StaffRegister(access, staff, lookup, customer) } },
    )
}

@Composable
private fun StaffRegister(
    access: WorkAccessRepository,
    staff: LoyaltyStaffSessionProvider,
    lookup: LoyaltyRegisterLookup,
    customer: LoyaltyCustomerTransport,
) {
    val grants by produceState(emptyList<WorkAccess>(), access) {
        value = access.currentPoints().getOrNull().orEmpty().filter {
            "quote" in it.capabilities && "confirm" in it.capabilities
        }
    }
    val session by produceState<LoyaltyStaffSession?>(null, grants, staff) {
        if (grants.isNotEmpty()) value = staff.open()
    }
    session?.takeIf { grants.isNotEmpty() }?.let { active ->
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            AndroidLoyaltyRegisterEntry(active, grants, lookup, customer)
        }
    }
}
