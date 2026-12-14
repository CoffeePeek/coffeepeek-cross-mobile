package com.coffeepeek.admin

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.BuildConfig
import com.coffeepeek.admin.di.loyalty.LocalLoyaltyAppSlots
import com.coffeepeek.admin.di.loyalty.LoyaltyAppSlots
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.network.SessionCredentials
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.loyalty.api.LoyaltyDrink
import com.coffeepeek.feature.loyalty.api.LoyaltyRegisterLookup
import com.coffeepeek.feature.loyalty.api.LoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.data.LoyaltyAccountReads
import com.coffeepeek.feature.loyalty.data.LoyaltyCustomerTransport
import com.coffeepeek.feature.loyalty.data.createLoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.domain.WorkAccess
import com.coffeepeek.feature.loyalty.domain.WorkAccessRepository
import com.coffeepeek.feature.loyalty.impl.ui.AndroidLoyaltyRegisterEntry
import com.coffeepeek.feature.loyalty.impl.ui.AndroidLoyaltyWalletEntry
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.koin.core.context.GlobalContext

internal fun isLocalLoyaltyBuild() = BuildConfig.DEBUG && BuildConfig.LOYALTY_LOCAL &&
    BuildConfig.FLAVOR == "direct" && BuildConfig.APPLICATION_ID == "com.coffeepeek.loyalty.local"

private fun isHostedPilot() = BuildConfig.DEBUG && BuildConfig.LOYALTY_PILOT &&
    BuildConfig.FLAVOR == "direct" && BuildConfig.APPLICATION_ID == "com.coffeepeek.loyalty.qa"

@Composable
internal fun ProvideAndroidLoyalty(context: Context, content: @Composable () -> Unit) {
    val slots = when {
        isLocalLoyaltyBuild() -> rememberLocalLoyalty(context)
        isHostedPilot() -> rememberHostedLoyalty()
        else -> NoLoyalty
    }
    CompositionLocalProvider(LocalLoyaltyAppSlots provides slots, content = content)
}

private val NoLoyalty = LoyaltyAppSlots()

@Composable
private fun rememberHostedLoyalty(): LoyaltyAppSlots {
    val graph = remember { GlobalContext.get() }
    val session = remember { graph.get<SessionReader>() }
    val current by session.observeSession().collectAsState(session.peekSession())
    val account = session.accountGeneration()
    if (!session.isActiveSession(current)) return NoLoyalty
    val clients = remember { graph.get<ApiClients>() }
    val runtime = remember(clients, account, current?.userId) {
        fun identity() = session.peekSession()?.takeIf(session::isActiveSession)?.userId
            ?.let { it to session.accountGeneration() }
        val customer = LoyaltyCustomerTransport(clients.client, ::identity)
        LoyaltyRuntime(customer, graph.get(), graph.get(), customer.registerLookup())
    }
    return rememberRuntimeSlots(runtime, false)
}

private class LoyaltyRuntime(
    val wallet: LoyaltyCustomerTransport,
    val access: WorkAccessRepository,
    val staff: LoyaltyStaffSessionProvider,
    val lookup: LoyaltyRegisterLookup,
)

@Composable
private fun rememberRuntimeSlots(runtime: LoyaltyRuntime, allowFixtureGuest: Boolean): LoyaltyAppSlots =
    remember(runtime, allowFixtureGuest) {
        LoyaltyAppSlots(
            wallet = { signedIn ->
                if (signedIn || allowFixtureGuest) Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    AndroidLoyaltyWalletEntry(runtime.wallet)
                }
            },
            register = { RegisterAccess(runtime) },
        )
    }

@Composable
private fun RegisterAccess(runtime: LoyaltyRuntime) {
    var grants by remember(runtime) { mutableStateOf(emptyList<WorkAccess>()) }
    var session by remember(runtime) { mutableStateOf<com.coffeepeek.feature.loyalty.api.LoyaltyStaffSession?>(null) }
    LaunchedEffect(runtime) {
        grants = runtime.access.currentPoints().getOrNull().orEmpty().filter {
            "quote" in it.capabilities && "confirm" in it.capabilities
        }
        if (grants.isNotEmpty()) session = runtime.staff.open()
    }
    session?.let { active -> Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        AndroidLoyaltyRegisterEntry(active, grants, runtime.lookup)
    } }
}

@Composable
private fun rememberLocalLoyalty(context: Context): LoyaltyAppSlots {
    val fixture by produceState<LocalFixture?>(null, context) {
        while (true) {
            value = withContext(Dispatchers.IO) { readFixture(context) }
            delay(2_000)
        }
    }
    val current = fixture ?: return NoLoyalty
    val staff = remember(current) { localClients(context, current, current.staffJwt, "staff") }
    val member = remember(current) { localClients(context, current, current.memberJwt, "member") }
    DisposableEffect(staff, member) {
        onDispose {
            listOf(staff, member).forEach {
                it.client.close(); it.plainClient.close(); it.imageClient.close(); it.uploadClient.close()
            }
        }
    }
    val runtime = remember(current, staff, member) {
        val employeeTransport = LoyaltyCustomerTransport(staff.client, current::staffIdentity)
        LoyaltyRuntime(
            LoyaltyCustomerTransport(member.client, current::memberIdentity),
            LoyaltyAccountReads(staff.client, current::staffIdentity),
            createLoyaltyStaffSessionProvider(staff.client, current::staffIdentity),
            employeeTransport.registerLookup(listOf(LoyaltyDrink(current.drinkId, "Эспрессо"))),
        )
    }
    return rememberRuntimeSlots(runtime, true)
}

private const val origin = "http://127.0.0.1:18441"

private data class LocalFixture(val staffJwt: String, val memberJwt: String, val expires: Instant, val drinkId: String) {
    override fun toString() = "LocalFixture(<redacted>)"
    private fun identity(role: String) = if (Instant.now() < expires) role to expires.toEpochMilli() else null
    fun staffIdentity() = identity("loyalty-local-staff")
    fun memberIdentity() = identity("loyalty-local-member")
}

private fun readFixture(context: Context): LocalFixture? = runCatching {
    val file = context.filesDir.resolve("loyalty-local-fixture.json")
    require(file.isFile && file.length() in 2..16_384)
    val json = JSONObject(file.readText())
    val expires = Instant.parse(json.getString("sessionEndsAtUtc"))
    fun token(key: String) = json.getString(key).also { require(it.length in 32..8192 && it.count { c -> c == '.' } == 2) }
    require(Instant.now() < expires && expires <= Instant.now().plusSeconds(600))
    LocalFixture(token("staffJwt"), token("memberJwt"), expires, UUID.fromString(json.getString("drinkDefinitionId")).toString())
}.getOrNull()

private fun localClients(context: Context, fixture: LocalFixture, jwt: String, role: String) = ApiClients(
    origin, context.cacheDir.resolve("loyalty-local-http-$role").path, false,
    credentials = object : SessionCredentials {
        override suspend fun load(): SessionTokens? =
            fixture.staffIdentity()?.let { SessionTokens(jwt, "fixture-not-refreshable") }
        override suspend fun save(tokens: SessionTokens?) = Unit
        override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?) = false
    },
    refreshWith = { { Result.failure(IllegalStateException("Refresh unavailable for local fixtures")) } },
    requireHttps = false,
)
