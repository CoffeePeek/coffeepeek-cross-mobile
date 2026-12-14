package com.coffeepeek.admin

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.BuildConfig
import com.coffeepeek.core.network.ApiClients
import com.coffeepeek.core.network.SessionCredentials
import com.coffeepeek.core.network.SessionTokens
import com.coffeepeek.feature.loyalty.data.LoyaltyAccountReads
import com.coffeepeek.feature.loyalty.data.createLoyaltyStaffSessionProvider
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

private const val origin = "http://127.0.0.1:18441"

internal fun isLocalLoyaltyBuild() = BuildConfig.DEBUG && BuildConfig.LOYALTY_LOCAL &&
    BuildConfig.FLAVOR == "direct" && BuildConfig.APPLICATION_ID == "com.coffeepeek.loyalty.local"

private class LocalFixture(
    private val staffJwt: String, private val expires: Instant,
    val initialDrink: String, val initialPresentation: String,
    val memberJwt: String, val membershipId: String,
) : SessionCredentials {
    fun identity() = if (Instant.now() < expires) "loyalty-local" to 1L else null
    override suspend fun load(): SessionTokens? =
        identity()?.let { SessionTokens(staffJwt, "fixture-not-refreshable") }
    override suspend fun save(tokens: SessionTokens?) = Unit
    override suspend fun replace(expected: SessionTokens, tokens: SessionTokens?) = false
}

private fun readFixture(context: Context): LocalFixture? = runCatching {
    val file = context.filesDir.resolve("loyalty-local-fixture.json")
    require(file.isFile && file.length() in 2..16_384)
    val json = JSONObject(file.readText())
    val expires = Instant.parse(json.getString("sessionEndsAtUtc"))
    val token = json.getString("staffJwt")
    require(token.length in 32..8192 && token.count { it == '.' } == 2)
    require(Instant.now() < expires && expires <= Instant.now().plusSeconds(600))
    LocalFixture(token, expires, json.optString("drinkDefinitionId"), json.optString("presentationToken"),
        json.getString("memberJwt"), UUID.fromString(json.getString("membershipId")).toString())
}.getOrNull()

private fun localClients(context: Context, fixture: LocalFixture) = ApiClients(
    origin, context.cacheDir.resolve("loyalty-local-http").path, false, credentials = fixture,
    refreshWith = { { Result.failure(IllegalStateException("Refresh unavailable for local fixtures")) } },
    requireHttps = false,
)

@Composable
internal fun LocalLoyaltyScreen(context: Context) {
    var fixture by remember { mutableStateOf(readFixture(context)) }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding().padding(24.dp)) {
            Text("Loyalty · локальный тест")
            val current = fixture
            if (current == null) {
                Text("Нет доступной тестовой сессии. Проверьте подключение к локальному стенду.")
                TextButton(onClick = { fixture = readFixture(context) }) { Text("Перечитать тестовую сессию") }
            } else {
                LocalPilotEntry(context, current)
            }
        }
    }
}

@Composable
private fun LocalPilotEntry(context: Context, fixture: LocalFixture) {
    val clients = remember(fixture) { localClients(context, fixture) }
    DisposableEffect(clients) {
        onDispose {
            clients.client.close()
            clients.plainClient.close()
            clients.imageClient.close()
            clients.uploadClient.close()
        }
    }
    val access = remember(clients) { LoyaltyAccountReads(clients.client, fixture::identity) }
    val provider = remember(clients) { createLoyaltyStaffSessionProvider(clients.client, fixture::identity) }
    PilotEntry(access, provider, Modifier, fixture.initialDrink, fixture.initialPresentation) {
        createLocalPresentation(clients, fixture)
    }
}

private suspend fun createLocalPresentation(clients: ApiClients, fixture: LocalFixture): String? {
    if (fixture.identity() == null) return null
    return try {
        val response = clients.plainClient.post("$origin/api/loyalty/presentations") {
            bearerAuth(fixture.memberJwt)
            contentType(ContentType.Application.Json)
            setBody(JSONObject().put("requestId", UUID.randomUUID().toString())
                .put("membershipId", fixture.membershipId).put("purpose", "Accrual").toString())
        }
        if (!response.status.isSuccess()) return null
        JSONObject(response.bodyAsText()).getJSONObject("data").getString("token").takeIf { it.length == 64 }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
